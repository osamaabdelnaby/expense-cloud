package com.expense.employee.controller;

import com.expense.common.dto.EmployeeDTO;
import com.expense.common.result.Result;
import com.expense.employee.service.EmployeeService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Employee profile endpoints (protected at the gateway via JWT).
 */
@RestController
@RequestMapping("/employee")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    @Value("${server.port}")
    private Integer port;

    /** Returns the employee profile and single-claim limit (cached). */
    @GetMapping("/{id}")
    public Result<EmployeeDTO> getEmployee(@PathVariable Long id) {
        return Result.success(employeeService.getEmployee(id));
    }

    /**
     * Returns the active server port so repeated gateway calls can be observed
     * alternating between the 8071 / 8072 instances (LoadBalancer verification).
     */
    @GetMapping("/port")
    public Result<Integer> getPort() {
        return Result.success(port);
    }

    /** Updates an employee profile; evicts the cached entry. */
    @PutMapping("/{id}")
    public Result<EmployeeDTO> updateEmployee(@PathVariable Long id, @RequestBody EmployeeDTO dto) {
        return Result.success(employeeService.updateEmployee(id, dto));
    }
}
