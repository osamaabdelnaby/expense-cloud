package com.expense.employee.controller;

import com.expense.common.result.Result;
import com.expense.employee.dto.LoginRequest;
import com.expense.employee.service.EmployeeService;
import com.expense.employee.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public authentication endpoint (whitelisted at the gateway).
 */
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final EmployeeService employeeService;

    /**
     * Validates {@code empCode} + {@code password} and returns a signed JWT
     * together with the employee metadata.
     */
    @PostMapping("/login")
    public Result<LoginVO> login(@RequestBody LoginRequest request) {
        return Result.success(employeeService.login(request.getEmpCode(), request.getPassword()));
    }
}
