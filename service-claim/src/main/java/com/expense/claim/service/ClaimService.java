package com.expense.claim.service;

import com.expense.claim.dto.ClaimSubmitRequest;
import com.expense.claim.dto.ClaimUpdateRequest;
import com.expense.common.vo.ClaimVO;

import java.util.List;

/**
 * Claim orchestration across the employee and budget providers.
 */
public interface ClaimService {

    /** Validate, reserve budget, persist and return the aggregated claim view. */
    ClaimVO submit(ClaimSubmitRequest request);

    /** Reimbursement history for an employee, enriched with employee & budget info. */
    List<ClaimVO> listByEmployee(Long employeeId);

    /**
     * Every claim across all employees, newest first, enriched with employee &
     * budget info. Backs the manager organisation-wide ledger on {@code /claims};
     * {@link #listByEmployee(Long)} keeps the staff personal scope intact.
     */
    List<ClaimVO> listAll();

    /** Approve a PENDING claim (budget stays reserved). */
    ClaimVO approve(Long claimId);

    /** Reject a PENDING claim and refund its reserved budget. */
    ClaimVO reject(Long claimId, String reason);

    /** Cancel a PENDING or APPROVED claim and refund its department budget. */
    ClaimVO cancel(Long claimId);

    /**
     * Edit the editable fields (category / amount / description) of a claim while
     * it is still {@code PENDING}. The reserved budget is adjusted to match any
     * amount change. Non-PENDING claims are rejected.
     */
    ClaimVO update(Long claimId, ClaimUpdateRequest request);
}
