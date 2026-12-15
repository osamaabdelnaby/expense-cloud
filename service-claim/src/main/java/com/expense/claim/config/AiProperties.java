package com.expense.claim.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

/**
 * Optional OpenAI-compatible LLM configuration bound from {@code ai.*}.
 *
 * <p>Every value is sourced from an environment variable (see application.yml) so
 * no key is ever hardcoded: {@code AI_API_KEY}, {@code AI_BASE_URL} and
 * {@code AI_MODEL}. When {@code api-key} is blank the Spend Assistant stays in
 * deterministic LOCAL RULES mode — nothing here is required to boot the service.
 *
 * <p>{@code @RefreshScope} lets Nacos Config push a new key/model at runtime.
 */
@Data
@Component
@RefreshScope
@ConfigurationProperties(prefix = "ai")
public class AiProperties {

    /** Bearer token for the chat-completions endpoint; blank disables AI mode. */
    private String apiKey = "";

    /** OpenAI-compatible base URL, e.g. {@code https://api.openai.com/v1}. */
    private String baseUrl = "https://api.openai.com/v1";

    /** Chat model name, e.g. {@code gpt-4o-mini}. */
    private String model = "gpt-4o-mini";

    /** Connect/read timeout in milliseconds before falling back to local rules. */
    private int timeoutMs = 8000;
}
