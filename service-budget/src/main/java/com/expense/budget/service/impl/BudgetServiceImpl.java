package com.expense.budget.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.expense.budget.entity.DepartmentBudget;
import com.expense.budget.mapper.DepartmentBudgetMapper;
import com.expense.budget.service.BudgetService;
import com.expense.common.dto.BudgetDTO;
import com.expense.common.exception.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class BudgetServiceImpl implements BudgetService {

    private final DepartmentBudgetMapper budgetMapper;

    @Override
    @Cacheable(value = "budget", key = "#departmentId")
    public BudgetDTO getBudget(Long departmentId) {
        DepartmentBudget budget = find(departmentId);
        if (budget == null) {
            throw new BizException("Department budget not found: " + departmentId);
        }
        return toDto(budget);
    }

    @Override
    @CacheEvict(value = "budget", key = "#departmentId")
    public BudgetDTO deduct(Long departmentId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException("Deduct amount must be greater than zero");
        }
        // Atomic conditional UPDATE — fails cleanly when frozen or underfunded.
        int rows = budgetMapper.deduct(departmentId, amount);
        if (rows == 0) {
            DepartmentBudget budget = find(departmentId);
            if (budget == null) {
                throw new BizException("Department budget not found: " + departmentId);
            }
            if (budget.getStatus() != null && budget.getStatus() == 0) {
                throw new BizException("Department budget is frozen: " + departmentId);
            }
            throw new BizException("Insufficient remaining budget for department " + departmentId
                    + ": remaining=" + budget.getRemainingBudget() + ", requested=" + amount);
        }
        return toDto(find(departmentId));
    }

    @Override
    @CacheEvict(value = "budget", key = "#departmentId")
    public BudgetDTO refund(Long departmentId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BizException("Refund amount must be greater than zero");
        }
        int rows = budgetMapper.refund(departmentId, amount);
        if (rows == 0) {
            DepartmentBudget budget = find(departmentId);
            if (budget == null) {
                throw new BizException("Department budget not found: " + departmentId);
            }
            throw new BizException("Refund exceeds used budget for department " + departmentId
                    + ": used=" + budget.getUsedBudget() + ", requested=" + amount);
        }
        return toDto(find(departmentId));
    }

    private DepartmentBudget find(Long departmentId) {
        return budgetMapper.selectOne(
                new LambdaQueryWrapper<DepartmentBudget>()
                        .eq(DepartmentBudget::getDepartmentId, departmentId));
    }

    private BudgetDTO toDto(DepartmentBudget budget) {
        if (budget == null) {
            return null;
        }
        BudgetDTO dto = new BudgetDTO();
        BeanUtils.copyProperties(budget, dto);
        return dto;
    }
}
