package com.expense.claim.feign;

import com.expense.common.dto.EmployeeDTO;
import com.expense.common.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

/**
 * Sentinel fallback for {@link EmployeeClient}.
 *
 * <p>When service-employee is unreachable, times out, or is circuit-broken by
 * Sentinel, the call resolves to a clean failed {@link Result} instead of leaking
 * a raw Feign/transport exception. Callers then surface a business error
 * (e.g. "Employee not found") and the claim is never persisted.
 */
@Slf4j
@Component
public class EmployeeClientFallbackFactory implements FallbackFactory<EmployeeClient> {

    @Override
    public EmployeeClient create(Throwable cause) {
        log.warn("[EmployeeClient] degraded, falling back to clean error. cause={}",
                cause == null ? "unknown" : cause.toString());
        return new EmployeeClient() {

            @Override
            public Result<EmployeeDTO> getEmployee(Long id) {
                return Result.fail(503, "service-employee unavailable: employee " + id + " could not be resolved");
            }

            @Override
            public Result<Integer> getPort() {
                return Result.fail(503, "service-employee unavailable: active port unknown");
            }
        };
    }
}
