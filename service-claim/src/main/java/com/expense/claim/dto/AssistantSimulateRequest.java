package com.expense.claim.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * Request body for {@code POST /claim/assistant/simulate}: a hypothetical,
 * NOT-yet-submitted spend the user wants to model against their live budget.
 *
 * <p>Only {@code amount} participates in the budget/policy math; {@code category}
 * is an optional free-form label (the UI sends Travel/Equipment/Meals/Office/Other)
 * echoed back for display and never validated against {@code t_expense_claim}.
 */
@Data
public class AssistantSimulateRequest {

    /** Hypothetical amount in CNY; required and must be {@code >= 0}. */
    private BigDecimal amount;

    /** Optional label for the simulated spend, e.g. {@code Travel}. */
    private String category;
}
