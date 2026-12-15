package com.expense.employee.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.expense.common.dto.EmployeeDTO;
import com.expense.common.exception.BizException;
import com.expense.common.util.JwtUtil;
import com.expense.employee.entity.Employee;
import com.expense.employee.mapper.EmployeeMapper;
import com.expense.employee.service.EmployeeService;
import com.expense.employee.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmployeeServiceImpl implements EmployeeService {

    private final EmployeeMapper employeeMapper;

    @Override
    public LoginVO login(String empCode, String password) {
        Employee employee = employeeMapper.selectOne(
                new LambdaQueryWrapper<Employee>().eq(Employee::getEmpCode, empCode));
        if (employee == null) {
            throw new BizException("Employee account does not exist: " + empCode);
        }
        if (!employee.getPassword().equals(password)) {
            throw new BizException("Incorrect password");
        }
        if (employee.getStatus() != null && employee.getStatus() == 0) {
            throw new BizException("Employee account is suspended: " + empCode);
        }

        LoginVO vo = new LoginVO();
        vo.setToken(JwtUtil.createToken(employee.getId(), employee.getEmpCode(), employee.getRole()));
        vo.setEmployee(toDto(employee));
        return vo;
    }

    @Override
    @Cacheable(value = "employee", key = "#id")
    public EmployeeDTO getEmployee(Long id) {
        Employee employee = employeeMapper.selectById(id);
        if (employee == null) {
            throw new BizException("Employee not found: " + id);
        }
        return toDto(employee);
    }

    @Override
    @CacheEvict(value = "employee", key = "#id")
    public EmployeeDTO updateEmployee(Long id, EmployeeDTO dto) {
        Employee employee = employeeMapper.selectById(id);
        if (employee == null) {
            throw new BizException("Employee not found: " + id);
        }
        if (dto.getEmpName() != null) {
            employee.setEmpName(dto.getEmpName());
        }
        if (dto.getDepartmentId() != null) {
            employee.setDepartmentId(dto.getDepartmentId());
        }
        if (dto.getDepartmentName() != null) {
            employee.setDepartmentName(dto.getDepartmentName());
        }
        if (dto.getRole() != null) {
            employee.setRole(dto.getRole());
        }
        if (dto.getSingleLimit() != null) {
            employee.setSingleLimit(dto.getSingleLimit());
        }
        if (dto.getStatus() != null) {
            employee.setStatus(dto.getStatus());
        }
        employeeMapper.updateById(employee);
        return toDto(employee);
    }

    private EmployeeDTO toDto(Employee employee) {
        EmployeeDTO dto = new EmployeeDTO();
        BeanUtils.copyProperties(employee, dto);
        return dto;
    }
}
