package com.expense.employee.service;

import com.expense.common.dto.EmployeeDTO;
import com.expense.employee.vo.LoginVO;

/**
 * Employee domain operations.
 */
public interface EmployeeService {

    /**
     * Validates the credentials and issues a JWT.
     *
     * @throws com.expense.common.exception.BizException when the account does
     *         not exist, the password is wrong, or the account is suspended
     */
    LoginVO login(String empCode, String password);

    /** Returns the employee profile (password excluded). Result is cached. */
    EmployeeDTO getEmployee(Long id);

    /** Updates an employee profile and evicts its cached entry. */
    EmployeeDTO updateEmployee(Long id, EmployeeDTO dto);
}
