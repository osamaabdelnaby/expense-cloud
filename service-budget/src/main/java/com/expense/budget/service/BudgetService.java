package com.expense.budget.service;

import com.expense.common.dto.BudgetDTO;

import java.math.BigDecimal;

/**
 * Department quarterly budget operations.
 */
public interface BudgetService {

    /** Quarterly budget summary for the given department. */
    BudgetDTO getBudget(Long departmentId);

    /** Validate balance and atomically deduct {@code amount}. */
    BudgetDTO deduct(Long departmentId, BigDecimal amount);

    /** Restore funds on claim cancellation. */
    BudgetDTO refund(Long departmentId, BigDecimal amount);
}
