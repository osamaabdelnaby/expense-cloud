package com.expense.budget.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.expense.budget.entity.DepartmentBudget;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

/**
 * Budget persistence. The deduct / refund statements are single atomic UPDATEs so
 * concurrent claims cannot overdraw a department budget.
 */
public interface DepartmentBudgetMapper extends BaseMapper<DepartmentBudget> {

    /**
     * Atomically reserve {@code amount} from an open department budget.
     *
     * @return number of rows updated (0 when the department is missing, frozen, or underfunded)
     */
    @Update("UPDATE t_department_budget "
            + "SET used_budget = used_budget + #{amount}, remaining_budget = remaining_budget - #{amount} "
            + "WHERE department_id = #{departmentId} "
            + "AND status = 1 "
            + "AND remaining_budget >= #{amount}")
    int deduct(@Param("departmentId") Long departmentId, @Param("amount") BigDecimal amount);

    /**
     * Atomically return {@code amount} to a department budget on claim cancellation.
     *
     * @return number of rows updated (0 when the department is missing or has less used budget)
     */
    @Update("UPDATE t_department_budget "
            + "SET used_budget = used_budget - #{amount}, remaining_budget = remaining_budget + #{amount} "
            + "WHERE department_id = #{departmentId} "
            + "AND used_budget >= #{amount}")
    int refund(@Param("departmentId") Long departmentId, @Param("amount") BigDecimal amount);
}
