package com.expense.budget.controller;

import com.expense.budget.service.BudgetService;
import com.expense.common.dto.BudgetDTO;
import com.expense.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * Department budget endpoints (protected at the gateway via JWT).
 */
@RestController
@RequestMapping("/budget")
@RequiredArgsConstructor
public class BudgetController {

    private final BudgetService budgetService;

    /** Quarterly budget summary for a department (cached). */
    @GetMapping("/dept/{deptId}")
    public Result<BudgetDTO> getBudget(@PathVariable Long deptId) {
        return Result.success(budgetService.getBudget(deptId));
    }

    /** Validate balance and deduct; evicts the cached summary. */
    @PostMapping("/deduct/{deptId}")
    public Result<BudgetDTO> deduct(@PathVariable Long deptId, @RequestParam BigDecimal amount) {
        return Result.success(budgetService.deduct(deptId, amount));
    }

    /** Restore funds on claim cancellation; evicts the cached summary. */
    @PostMapping("/refund/{deptId}")
    public Result<BudgetDTO> refund(@PathVariable Long deptId, @RequestParam BigDecimal amount) {
        return Result.success(budgetService.refund(deptId, amount));
    }
}
