package com.expense.claim.feign;

import com.expense.common.dto.BudgetDTO;
import com.expense.common.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Sentinel fallback for {@link BudgetClient}.
 *
 * <p>When service-budget is unreachable, times out, or is circuit-broken by
 * Sentinel, the call resolves to a clean failed {@link Result}.
 *
 * <p><b>Safety:</b> {@code deduct} and {@code refund} must never report a false
 * success — doing so would corrupt the department budget (a claim persisted
 * without a reservation, or funds released that were never taken). They
 * therefore always return a failure, which makes the orchestrator abort the
 * flow with a business error.
 */
@Slf4j
@Component
public class BudgetClientFallbackFactory implements FallbackFactory<BudgetClient> {

    @Override
    public BudgetClient create(Throwable cause) {
        log.warn("[BudgetClient] degraded, falling back to clean error. cause={}",
                cause == null ? "unknown" : cause.toString());
        return new BudgetClient() {

            @Override
            public Result<BudgetDTO> getBudget(Long deptId) {
                return Result.fail(503, "service-budget unavailable: budget for department " + deptId + " is unknown");
            }

            @Override
            public Result<BudgetDTO> deduct(Long deptId, BigDecimal amount) {
                return Result.fail(503, "service-budget unavailable: deduction for department " + deptId + " was not applied");
            }

            @Override
            public Result<BudgetDTO> refund(Long deptId, BigDecimal amount) {
                return Result.fail(503, "service-budget unavailable: refund for department " + deptId + " was not applied");
            }
        };
    }
}
