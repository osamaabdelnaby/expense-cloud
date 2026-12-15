package com.expense.claim.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * Inbound payload for {@code PUT /claim/{id}}. Carries only the fields that
 * remain editable while a claim is still {@code PENDING}; the employee,
 * department and status are owned by the service.
 */
@Data
public class ClaimUpdateRequest {

    /** TRAVEL | HOTEL | CLIENT_MEAL | EQUIPMENT. */
    private String category;

    private BigDecimal amount;

    private String description;

    private String attachments;
}
