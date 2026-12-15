package com.expense.common.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * Optional interactive payload attached to an {@link AssistantReply}. The
 * {@code type} discriminates the card so the UI can pick the right renderer;
 * currently only {@code WHAT_IF_SIMULATOR} is produced.
 */
@Data
public class AssistantCard implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Card discriminator: {@code "WHAT_IF_SIMULATOR"}. */
    private String type;

    /** Present when {@code type == "WHAT_IF_SIMULATOR"}. */
    private BudgetSimulationView simulation;

    public static AssistantCard whatIfSimulator(BudgetSimulationView simulation) {
        AssistantCard card = new AssistantCard();
        card.setType("WHAT_IF_SIMULATOR");
        card.setSimulation(simulation);
        return card;
    }
}
