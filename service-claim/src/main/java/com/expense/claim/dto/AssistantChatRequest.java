package com.expense.claim.dto;

import lombok.Data;

/**
 * Request body for {@code POST /claim/assistant/chat}: the user's question plus a
 * compact snapshot of the live view state, so the assistant can answer expense
 * questions without the server having to re-fetch employee/budget/claim data.
 */
@Data
public class AssistantChatRequest {

    private String question;

    private AssistantContext context;
}
