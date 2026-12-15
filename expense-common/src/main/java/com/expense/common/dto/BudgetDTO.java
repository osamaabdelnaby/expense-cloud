package com.expense.common.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Department quarterly budget exchanged between services. Mirrors
 * {@code t_department_budget}.
 */
@Data
public class BudgetDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long departmentId;
    private String departmentName;
    /** Budget period identifier, e.g. {@code 2026-Q4}. */
    private String fiscalQuarter;
    private BigDecimal totalBudget;
    private BigDecimal usedBudget;
    private BigDecimal remainingBudget;
    /** Budget lock state: 1 = open for claims, 0 = frozen. */
    private Integer status;
}
