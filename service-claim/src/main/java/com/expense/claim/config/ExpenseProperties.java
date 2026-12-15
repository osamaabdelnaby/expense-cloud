package com.expense.claim.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Dynamic business thresholds bound from {@code expense.*} configuration.
 *
 * <p>{@code @RefreshScope} lets Nacos Config push a new
 * {@code expense.auto-approve-threshold} at runtime without a restart: the bean
 * is recreated on the next access after a config change.
 */
@Data
@Component
@RefreshScope
@ConfigurationProperties(prefix = "expense")
public class ExpenseProperties {

    /**
     * Claims whose amount is less than or equal to this value are auto-approved;
     * larger claims are routed to PENDING_REVIEW.
     */
    private BigDecimal autoApproveThreshold = new BigDecimal("1000");
}
