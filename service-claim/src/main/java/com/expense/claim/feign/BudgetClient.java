package com.expense.claim.feign;

import com.expense.common.dto.BudgetDTO;
import com.expense.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.math.BigDecimal;

/**
 * Declarative client for the budget provider. Resolved through
 * Spring Cloud LoadBalancer against the {@code service-budget} instance.
 *
 * <p>A Sentinel {@link org.springframework.cloud.openfeign.FallbackFactory} turns
 * downstream outages into clean failed {@code Result}s (see
 * {@link BudgetClientFallbackFactory}).
 */
@FeignClient(name = "service-budget", path = "/budget",
        fallbackFactory = BudgetClientFallbackFactory.class)
public interface BudgetClient {

    /** Quarterly budget summary for a department (cached on the provider side). */
    @GetMapping("/dept/{deptId}")
    Result<BudgetDTO> getBudget(@PathVariable("deptId") Long deptId);

    /** Validate balance and atomically deduct; evicts the provider cache. */
    @PostMapping("/deduct/{deptId}")
    Result<BudgetDTO> deduct(@PathVariable("deptId") Long deptId, @RequestParam("amount") BigDecimal amount);

    /** Restore funds on claim cancellation; evicts the provider cache. */
    @PostMapping("/refund/{deptId}")
    Result<BudgetDTO> refund(@PathVariable("deptId") Long deptId, @RequestParam("amount") BigDecimal amount);
}
