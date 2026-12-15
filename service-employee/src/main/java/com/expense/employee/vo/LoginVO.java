package com.expense.employee.vo;

import com.expense.common.dto.EmployeeDTO;
import lombok.Data;

import java.io.Serializable;

/**
 * Login result: the signed JWT plus the authenticated employee metadata.
 */
@Data
public class LoginVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Signed HS256 JWT to be sent as {@code Authorization: Bearer <token>}. */
    private String token;
    private EmployeeDTO employee;
}
