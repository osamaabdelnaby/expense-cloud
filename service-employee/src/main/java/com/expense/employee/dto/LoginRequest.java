package com.expense.employee.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * Credentials submitted to {@code POST /auth/login}.
 */
@Data
public class LoginRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private String empCode;
    private String password;
}
