package com.expense.common.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Aggregated reimbursement view returned by service-claim: the persisted
 * claim record enriched with the employee profile and the department
 * budget state after deduction.
 */
@Data
public class ClaimVO implements Serializable {

    private static final long serialVersionUID = 1L;

    // --- claim record (t_expense_claim) ---
    private Long id;
    private String claimNo;
    private Long employeeId;
    private Long departmentId;
    /** TRAVEL | HOTEL | CLIENT_MEAL | EQUIPMENT. */
    private String category;
    private BigDecimal amount;
    private String description;
    /** PENDING | APPROVED | REJECTED | CANCELLED. */
    private String status;
    private String rejectReason;
    private String attachments;
    private LocalDateTime createdAt;

    // --- aggregated employee info ---
    private String employeeName;
    private String employeeRole;

    // --- aggregated department budget info ---
    private String departmentName;
    /** Remaining budget after this claim was deducted. */
    private BigDecimal remainingBudget;
}
