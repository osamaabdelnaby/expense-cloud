package com.expense.claim.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * Inbound payload for {@code POST /claim/submit}.
 */
@Data
public class ClaimSubmitRequest {

    private Long employeeId;

    /** TRAVEL | HOTEL | CLIENT_MEAL | EQUIPMENT. */
    private String category;

    private BigDecimal amount;

    private String description;

    private String attachments;
}
