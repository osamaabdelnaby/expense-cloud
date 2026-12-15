package com.expense.common.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Employee profile exchanged between services. Mirrors {@code t_employee}
 * but never carries the password field.
 */
@Data
public class EmployeeDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String empCode;
    private String empName;
    private Long departmentId;
    private String departmentName;
    /** Authorization role: {@code STAFF} or {@code MANAGER}. */
    private String role;
    /** Maximum amount allowed per single claim. */
    private BigDecimal singleLimit;
    /** Employment status: 1 = active, 0 = suspended. */
    private Integer status;
}
