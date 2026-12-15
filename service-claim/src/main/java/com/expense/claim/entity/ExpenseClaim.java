package com.expense.claim.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Persistent view of {@code t_expense_claim}. Never exposed across services;
 * callers exchange {@code com.expense.common.vo.ClaimVO} instead.
 */
@Data
@TableName("t_expense_claim")
public class ExpenseClaim {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** Business number, e.g. {@code CLM202611240001}. */
    private String claimNo;

    private Long employeeId;

    private Long departmentId;

    /** TRAVEL | HOTEL | CLIENT_MEAL | EQUIPMENT. */
    private String category;

    private BigDecimal amount;

    private String description;

    /** PENDING | APPROVED | REJECTED | CANCELLED. */
    private String status;

    /** Audit note recorded on reject / cancel. */
    private String rejectReason;

    /** Optional receipt/picture attachments (comma-separated URLs). */
    private String attachments;

    private LocalDateTime createdAt;
}
