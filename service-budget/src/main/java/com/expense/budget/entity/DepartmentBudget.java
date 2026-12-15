package com.expense.budget.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Persistent view of {@code t_department_budget}. Never exposed across services;
 * callers exchange {@code com.expense.common.dto.BudgetDTO} instead.
 */
@Data
@TableName("t_department_budget")
public class DepartmentBudget {

    @TableId(type = IdType.AUTO)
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
