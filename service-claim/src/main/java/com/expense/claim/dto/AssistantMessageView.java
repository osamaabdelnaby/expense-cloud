package com.expense.claim.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * One stored conversation turn returned by {@code GET /claim/assistant/history}.
 *
 * <p>Deliberately omits {@code userId}: the caller only ever receives their own
 * messages, so the owner id never needs to leave the service.
 */
@Data
public class AssistantMessageView {

    private Long id;

    /** {@code user} or {@code assistant}. */
    private String role;

    private String content;

    private LocalDateTime createdAt;
}
