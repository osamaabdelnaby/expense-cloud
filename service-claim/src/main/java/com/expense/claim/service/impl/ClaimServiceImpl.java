package com.expense.claim.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.expense.claim.config.ExpenseProperties;
import com.expense.claim.dto.ClaimSubmitRequest;
import com.expense.claim.dto.ClaimUpdateRequest;
import com.expense.claim.entity.ExpenseClaim;
import com.expense.claim.feign.BudgetClient;
import com.expense.claim.feign.EmployeeClient;
import com.expense.claim.mapper.ExpenseClaimMapper;
import com.expense.claim.service.ClaimService;
import com.expense.common.dto.BudgetDTO;
import com.expense.common.dto.EmployeeDTO;
import com.expense.common.exception.BizException;
import com.expense.common.result.Result;
import com.expense.common.vo.ClaimVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class ClaimServiceImpl implements ClaimService {

    /** Business status codes returned by provider services. */
    private static final String STATUS_APPROVED = "APPROVED";
    /** Every newly created claim starts here, awaiting an explicit manager decision. */
    private static final String STATUS_PENDING = "PENDING";
    /** Legacy pending code — still recognised so pre-existing rows keep working. */
    private static final String STATUS_PENDING_REVIEW = "PENDING_REVIEW";
    private static final String STATUS_REJECTED = "REJECTED";
    private static final String STATUS_CANCELLED = "CANCELLED";

    private static final Set<String> CATEGORIES =
            Set.of("TRAVEL", "HOTEL", "CLIENT_MEAL", "EQUIPMENT");

    private final ExpenseClaimMapper claimMapper;
    private final EmployeeClient employeeClient;
    private final BudgetClient budgetClient;
    private final ExpenseProperties expenseProperties;

    @Override
    public ClaimVO submit(ClaimSubmitRequest request) {
        validateRequest(request);

        // 1) Employee profile: must exist and be active.
        EmployeeDTO employee = requireEmployee(request.getEmployeeId());
        if (employee.getStatus() != null && employee.getStatus() == 0) {
            throw new BizException("Employee account is suspended: " + employee.getEmpCode());
        }

        // 2) Single-claim limit must not be exceeded.
        if (employee.getSingleLimit() != null
                && request.getAmount().compareTo(employee.getSingleLimit()) > 0) {
            throw new BizException("Amount " + request.getAmount()
                    + " exceeds the single-claim limit " + employee.getSingleLimit());
        }

        // 3) New claims always enter review as PENDING — no auto-approval on creation.
        //    The Nacos-driven threshold stays bound to a live @RefreshScope bean, but is
        //    no longer used to decide the initial status.
        log.info("Creating claim for employee {} — expense.auto-approve-threshold={} (claims are always created PENDING)",
                employee.getEmpCode(), expenseProperties.getAutoApproveThreshold());

        // Build the claim (including its business number) *before* touching the budget,
        // so the only step after the reservation is the single local insert.
        ExpenseClaim claim = new ExpenseClaim();
        claim.setClaimNo(generateClaimNo());
        claim.setEmployeeId(employee.getId());
        claim.setDepartmentId(employee.getDepartmentId());
        claim.setCategory(request.getCategory());
        claim.setAmount(request.getAmount());
        claim.setDescription(request.getDescription());
        claim.setAttachments(request.getAttachments());
        claim.setStatus(STATUS_PENDING);
        claim.setCreatedAt(LocalDateTime.now());

        // 4) Reserve the department budget through OpenFeign (atomic on the provider).
        //    The reservation is finalised on APPROVE and released on REJECT / CANCEL.
        BudgetDTO budget = deductBudget(employee.getDepartmentId(), request.getAmount());

        try {
            claimMapper.insert(claim);
        } catch (RuntimeException ex) {
            // Compensating transaction: the reservation already succeeded, so release it
            // when the claim cannot be persisted — otherwise the department budget would be
            // permanently debited for a claim that does not exist.
            releaseReservation(employee.getDepartmentId(), request.getAmount(), ex);
            throw new BizException("Claim could not be created; the reserved budget was released");
        }

        return toVo(claim, employee, budget.getRemainingBudget());
    }

    @Override
    public List<ClaimVO> listByEmployee(Long employeeId) {
        List<ExpenseClaim> claims = claimMapper.selectList(
                new LambdaQueryWrapper<ExpenseClaim>()
                        .eq(ExpenseClaim::getEmployeeId, employeeId)
                        .orderByDesc(ExpenseClaim::getCreatedAt));
        return enrich(claims);
    }

    @Override
    public List<ClaimVO> listAll() {
        List<ExpenseClaim> claims = claimMapper.selectList(
                new LambdaQueryWrapper<ExpenseClaim>()
                        .orderByDesc(ExpenseClaim::getCreatedAt));
        return enrich(claims);
    }

    /**
     * Enrich raw claims with the submitter profile and the department's remaining
     * budget. Both lookups are cached per id so an organisation-wide list does not
     * fan out one Feign call per row.
     */
    private List<ClaimVO> enrich(List<ExpenseClaim> claims) {
        Map<Long, EmployeeDTO> employeeCache = new HashMap<>();
        Map<Long, BigDecimal> budgetCache = new HashMap<>();

        List<ClaimVO> result = new ArrayList<>(claims.size());
        for (ExpenseClaim claim : claims) {
            Long employeeId = claim.getEmployeeId();
            Long departmentId = claim.getDepartmentId();
            if (!employeeCache.containsKey(employeeId)) {
                employeeCache.put(employeeId, fetchEmployeeQuietly(employeeId));
            }
            if (!budgetCache.containsKey(departmentId)) {
                budgetCache.put(departmentId, fetchRemainingQuietly(departmentId));
            }
            result.add(toVo(claim, employeeCache.get(employeeId), budgetCache.get(departmentId)));
        }
        return result;
    }

    @Override
    public ClaimVO approve(Long claimId) {
        ExpenseClaim claim = requireClaim(claimId);
        if (!isPending(claim.getStatus())) {
            throw new BizException(400, "Only PENDING claims can be approved, current="
                    + claim.getStatus());
        }
        // Approval keeps the budget reserved (deducted on submit) — status only.
        claim.setStatus(STATUS_APPROVED);
        claim.setRejectReason(null);
        claimMapper.updateById(claim);

        EmployeeDTO employee = fetchEmployeeQuietly(claim.getEmployeeId());
        return toVo(claim, employee, fetchRemainingQuietly(claim.getDepartmentId()));
    }

    @Override
    public ClaimVO reject(Long claimId, String reason) {
        ExpenseClaim claim = requireClaim(claimId);
        if (!isPending(claim.getStatus())) {
            throw new BizException(400, "Only PENDING claims can be rejected, current="
                    + claim.getStatus());
        }

        // Return the reserved budget through OpenFeign before flipping the status.
        Result<BudgetDTO> refund = budgetClient.refund(claim.getDepartmentId(), claim.getAmount());
        requireSuccess(refund, "Budget refund failed for claim " + claimId);

        claim.setStatus(STATUS_REJECTED);
        claim.setRejectReason(reason == null || reason.isBlank()
                ? "Rejected by reviewer" : reason.trim());
        claimMapper.updateById(claim);

        EmployeeDTO employee = fetchEmployeeQuietly(claim.getEmployeeId());
        return toVo(claim, employee, refund.getData().getRemainingBudget());
    }

    @Override
    public ClaimVO cancel(Long claimId) {
        ExpenseClaim claim = requireClaim(claimId);
        if (!isPending(claim.getStatus()) && !STATUS_APPROVED.equals(claim.getStatus())) {
            throw new BizException(400, "Only PENDING or APPROVED claims can be cancelled, current="
                    + claim.getStatus());
        }

        // Refund the reserved budget through OpenFeign before flipping the status.
        Result<BudgetDTO> refund = budgetClient.refund(claim.getDepartmentId(), claim.getAmount());
        requireSuccess(refund, "Budget refund failed for claim " + claimId);
        BigDecimal remaining = refund.getData().getRemainingBudget();

        claim.setStatus(STATUS_CANCELLED);
        claim.setRejectReason("Cancelled by employee");
        claimMapper.updateById(claim);

        EmployeeDTO employee = fetchEmployeeQuietly(claim.getEmployeeId());
        return toVo(claim, employee, remaining);
    }

    @Override
    public ClaimVO update(Long claimId, ClaimUpdateRequest request) {
        ExpenseClaim claim = requireClaim(claimId);
        if (!isPending(claim.getStatus())) {
            // Editing is only allowed while the claim is still awaiting a decision.
            throw new BizException(400,
                    "Only PENDING claims can be edited, current=" + claim.getStatus());
        }
        validateUpdate(request);

        // The employee's single-claim limit still applies to the edited amount.
        EmployeeDTO employee = requireEmployee(claim.getEmployeeId());
        if (employee.getSingleLimit() != null
                && request.getAmount().compareTo(employee.getSingleLimit()) > 0) {
            throw new BizException("Amount " + request.getAmount()
                    + " exceeds the single-claim limit " + employee.getSingleLimit());
        }

        BigDecimal oldAmount = claim.getAmount();
        BigDecimal newAmount = request.getAmount();
        int delta = newAmount.compareTo(oldAmount);

        BigDecimal remaining;
        if (delta > 0) {
            // The reservation must grow: deduct the difference, then persist the edit.
            BigDecimal extra = newAmount.subtract(oldAmount);
            BudgetDTO budget = deductBudget(claim.getDepartmentId(), extra);
            remaining = budget.getRemainingBudget();
            try {
                applyUpdate(claim, request);
            } catch (RuntimeException ex) {
                releaseReservation(claim.getDepartmentId(), extra, ex);
                throw new BizException("Claim could not be updated; the extra reservation was released");
            }
        } else if (delta < 0) {
            // The reservation must shrink: refund the difference, then persist the edit.
            BigDecimal back = oldAmount.subtract(newAmount);
            Result<BudgetDTO> refund = budgetClient.refund(claim.getDepartmentId(), back);
            requireSuccess(refund, "Budget adjustment failed for claim " + claimId);
            remaining = refund.getData().getRemainingBudget();
            applyUpdate(claim, request);
        } else {
            applyUpdate(claim, request);
            remaining = fetchRemainingQuietly(claim.getDepartmentId());
        }

        return toVo(claim, employee, remaining);
    }

    // ----------------------------------------------------------------- helpers

    private ExpenseClaim requireClaim(Long claimId) {
        ExpenseClaim claim = claimMapper.selectById(claimId);
        if (claim == null) {
            throw new BizException("Claim not found: " + claimId);
        }
        return claim;
    }

    private void validateRequest(ClaimSubmitRequest request) {
        if (request == null) {
            throw new BizException("Claim payload is required");
        }
        if (request.getEmployeeId() == null) {
            throw new BizException("employeeId is required");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException("Claim amount must be greater than zero");
        }
        if (request.getCategory() == null || !CATEGORIES.contains(request.getCategory())) {
            throw new BizException("Unsupported claim category: " + request.getCategory()
                    + " (expected one of " + CATEGORIES + ")");
        }
        if (request.getDescription() == null || request.getDescription().isBlank()) {
            throw new BizException("description is required");
        }
    }

    private void validateUpdate(ClaimUpdateRequest request) {
        if (request == null) {
            throw new BizException("Claim payload is required");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException("Claim amount must be greater than zero");
        }
        if (request.getCategory() == null || !CATEGORIES.contains(request.getCategory())) {
            throw new BizException("Unsupported claim category: " + request.getCategory()
                    + " (expected one of " + CATEGORIES + ")");
        }
        if (request.getDescription() == null || request.getDescription().isBlank()) {
            throw new BizException("description is required");
        }
    }

    /** Copy the editable fields onto the entity and persist them. */
    private void applyUpdate(ExpenseClaim claim, ClaimUpdateRequest request) {
        claim.setCategory(request.getCategory());
        claim.setAmount(request.getAmount());
        claim.setDescription(request.getDescription());
        claim.setAttachments(request.getAttachments());
        claimMapper.updateById(claim);
    }

    /** A claim is editable / reviewable while it is still PENDING (or legacy PENDING_REVIEW). */
    private boolean isPending(String status) {
        return STATUS_PENDING.equals(status) || STATUS_PENDING_REVIEW.equals(status);
    }

    private EmployeeDTO requireEmployee(Long employeeId) {
        Result<EmployeeDTO> result = employeeClient.getEmployee(employeeId);
        if (result == null || result.getCode() != Result.SUCCESS_CODE || result.getData() == null) {
            throw new BizException("Employee not found: " + employeeId);
        }
        return result.getData();
    }

    private EmployeeDTO fetchEmployeeQuietly(Long employeeId) {
        try {
            Result<EmployeeDTO> result = employeeClient.getEmployee(employeeId);
            return result != null && result.getCode() == Result.SUCCESS_CODE ? result.getData() : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private BudgetDTO deductBudget(Long departmentId, BigDecimal amount) {
        Result<BudgetDTO> result = budgetClient.deduct(departmentId, amount);
        requireSuccess(result, "Budget deduction rejected for department " + departmentId);
        return result.getData();
    }

    private BigDecimal fetchRemainingQuietly(Long departmentId) {
        try {
            Result<BudgetDTO> result = budgetClient.getBudget(departmentId);
            return result != null && result.getCode() == Result.SUCCESS_CODE && result.getData() != null
                    ? result.getData().getRemainingBudget()
                    : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private void requireSuccess(Result<BudgetDTO> result, String failureMessage) {
        if (result == null) {
            throw new BizException(failureMessage + " (budget service unavailable)");
        }
        if (result.getCode() != Result.SUCCESS_CODE || result.getData() == null) {
            throw new BizException(failureMessage + ": " + result.getMsg());
        }
    }

    /**
     * Compensating action for {@link #submit}: best-effort refund of a budget
     * reservation whose claim could not be persisted.
     *
     * <p>Safe against duplicate refunds: the claim was never inserted, so it can
     * never be rejected/cancelled later, and the provider's atomic refund guard
     * ({@code WHERE used_budget >= amount}) keeps balances non-negative.
     */
    private void releaseReservation(Long departmentId, BigDecimal amount, RuntimeException cause) {
        log.error("Releasing budget reservation after submit failure: department={}, amount={}, cause={}",
                departmentId, amount, cause.getMessage(), cause);
        try {
            Result<BudgetDTO> refund = budgetClient.refund(departmentId, amount);
            if (refund == null || refund.getCode() != Result.SUCCESS_CODE) {
                log.error("Compensating refund did not succeed for department {}: {}",
                        departmentId, refund == null ? "no response from service-budget" : refund.getMsg());
            }
        } catch (Exception compensationEx) {
            // Best effort — never let the compensation mask the original persistence failure.
            log.error("Compensating refund threw for department {}: {}",
                    departmentId, compensationEx.getMessage(), compensationEx);
        }
    }

    private String generateClaimNo() {
        String prefix = "CLM" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        Long todayCount = claimMapper.selectCount(
                new LambdaQueryWrapper<ExpenseClaim>().likeRight(ExpenseClaim::getClaimNo, prefix));
        long sequence = (todayCount == null ? 0L : todayCount) + 1;
        return prefix + String.format("%04d", sequence);
    }

    private ClaimVO toVo(ExpenseClaim claim, EmployeeDTO employee, BigDecimal remainingBudget) {
        ClaimVO vo = new ClaimVO();
        BeanUtils.copyProperties(claim, vo);
        if (employee != null) {
            vo.setEmployeeName(employee.getEmpName());
            vo.setEmployeeRole(employee.getRole());
            vo.setDepartmentName(employee.getDepartmentName());
        }
        vo.setRemainingBudget(remainingBudget);
        return vo;
    }
}
