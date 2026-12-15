package com.expense.common.vo;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Spend Assistant reply returned by {@code POST /service-claim/claim/assistant/chat}.
 *
 * <p>Always carried inside a successful {@code Result} (HTTP 200) so the UI never
 * receives a hard failure: {@code source} tells the widget which engine produced
 * the answer — {@code "AI"} for the configured LLM, {@code "LOCAL_RULES"} for the
 * deterministic fallback.
 */
@Data
public class AssistantReply implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Answer engine: {@code "AI"} or {@code "LOCAL_RULES"}. */
    private String source;

    /** The natural-language answer shown to the user. */
    private String answer;

    /** Model used for an AI answer, or {@code "local-rules"} for the fallback. */
    private String model;

    /** Optional note explaining a degraded/fallback path; {@code null} when clean. */
    private String notice;

    /**
     * Optional interactive card (e.g. a {@code WHAT_IF_SIMULATOR} payload) rendered
     * alongside the text answer; {@code null} for plain-text replies.
     */
    private AssistantCard card;

    // ---- Persistence metadata (populated by service-claim on the /chat path) ----

    /** Owner of this turn: the authenticated employee id (JWT subject). */
    private Long userId;

    /** Stored id of the persisted user message, or {@code null} when none was stored. */
    private Long userMessageId;

    /** Stored id of the persisted assistant reply. */
    private Long assistantMessageId;

    /** Server timestamp of the persisted assistant reply. */
    private LocalDateTime createdAt;
}
