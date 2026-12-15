package com.expense.employee.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * Persistence entity mapped to {@code t_employee}.
 */
@Data
@TableName("t_employee")
public class Employee implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private String empCode;
    private String password;
    private String empName;
    private Long departmentId;
    private String departmentName;
    /** STAFF or MANAGER. */
    private String role;
    /** Maximum amount allowed per single claim. */
    private BigDecimal singleLimit;
    /** 1 = active, 0 = suspended. */
    private Integer status;
}
