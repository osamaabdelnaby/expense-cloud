package com.expense.claim.feign;

import com.expense.common.dto.EmployeeDTO;
import com.expense.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Declarative client for the employee provider. Resolved through
 * Spring Cloud LoadBalancer against the {@code service-employee} instances.
 *
 * <p>A Sentinel {@link org.springframework.cloud.openfeign.FallbackFactory} turns
 * downstream outages into clean failed {@code Result}s (see
 * {@link EmployeeClientFallbackFactory}).
 */
@FeignClient(name = "service-employee", path = "/employee",
        fallbackFactory = EmployeeClientFallbackFactory.class)
public interface EmployeeClient {

    /** Employee profile + single-claim limit (cached on the provider side). */
    @GetMapping("/{id}")
    Result<EmployeeDTO> getEmployee(@PathVariable("id") Long id);

    /** Active provider port — used to demonstrate client-side load balancing. */
    @GetMapping("/port")
    Result<Integer> getPort();
}
