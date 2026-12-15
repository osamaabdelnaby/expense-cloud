package com.expense.claim.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Persistent view of {@code t_assistant_chat_message}: one durable turn of the
 * Spend Assistant conversation, always owned by a single authenticated user.
 *
 * <p>Every query is scoped by {@link #userId}, which is the JWT subject (employee
 * id) resolved by {@code AssistantAuthInterceptor} — it is never read from the
 * request body, so one user can never see another user's history.
 */
@Data
@TableName("t_assistant_chat_message")
public class AssistantChatMessage {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** Owner: the authenticated employee id (JWT subject). */
    private Long userId;

    /** {@code user} (the human prompt) or {@code assistant} (the reply). */
    private String role;

    private String content;

    private LocalDateTime createdAt;
}
