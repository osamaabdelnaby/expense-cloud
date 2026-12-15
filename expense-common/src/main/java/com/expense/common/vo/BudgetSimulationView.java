package com.expense.common.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Read-only result of a "what-if" budget simulation, returned by
 * {@code POST /service-claim/claim/assistant/simulate} and carried inside a
 * {@link AssistantCard} for the chat flow.
 *
 * <p>Every figure is derived from the caller's live department budget, their
 * single-claim limit and their existing claims. Nothing is ever written: a
 * simulation NEVER inserts, updates or deletes a claim or budget row.
 */
@Data
public class BudgetSimulationView implements Serializable {

    private static final long serialVersionUID = 1L;

    // ---- the hypothetical scenario (echoed back) ----

    /** Simulated amount in CNY. */
    private BigDecimal amount;

    /** Optional scenario label (Travel/Equipment/Meals/Office/Other). */
    private String category;

    // ---- current (before) figures ----

    private BigDecimal currentBudgetTotal;
    private BigDecimal currentUsed;
    private BigDecimal currentRemaining;

    // ---- projected (after) figures ----

    private BigDecimal projectedUsed;
    private BigDecimal projectedRemaining;

    /** Simulated used / total as a whole percent (can exceed 100 when over budget). */
    private int projectedBurnPercent;

    // ---- policy checks ----

    private BigDecimal singleClaimLimit;

    /** {@code true} when {@code amount} is within the caller's single-claim limit. */
    private boolean withinSingleClaimLimit;

    /** {@code true} when the projected usage still fits inside the department budget. */
    private boolean withinBudget;

    /** Overall verdict: {@code SAFE} | {@code WARNING} | {@code EXCEEDS_LIMIT}. */
    private String status;

    /** Concise, human-readable summary of the budget and policy impact. */
    private String explanation;
}
