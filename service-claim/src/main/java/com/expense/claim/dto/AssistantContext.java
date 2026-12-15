package com.expense.claim.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * Live view snapshot sent with a Spend Assistant question. Mirrors the shape
 * produced by the front-end {@code buildSpendContext()} helper; unknown fields
 * (e.g. {@code largest}) are ignored by Jackson.
 */
@Data
public class AssistantContext {

    private Employee employee;
    private Budget budget;
    private Stats stats;

    @Data
    public static class Employee {
        private String empName;
        private String departmentName;
        /** {@code STAFF} or {@code MANAGER}. */
        private String role;
        private BigDecimal singleLimit;
    }

    @Data
    public static class Budget {
        private String departmentName;
        private String fiscalQuarter;
        private BigDecimal totalBudget;
        private BigDecimal usedBudget;
        private BigDecimal remainingBudget;
    }

    @Data
    public static class Stats {
        private int claimCount;
        private int pending;
        private int approved;
        private int rejected;
        private int cancelled;
        private BigDecimal amountTotal;
        private int usedPercent;
    }
}
