-- Seed department budgets
-- dept 1 = R&D Center, dept 2 = Enterprise Sales (matches t_employee.department_id)
-- status : 1 = open for claims, 0 = frozen
INSERT INTO t_department_budget (department_id, department_name, fiscal_quarter, total_budget, used_budget, remaining_budget, status) VALUES
    (1, 'R&D Center',       '2026-Q4', 50000.00, 0.00, 50000.00, 1),
    (2, 'Enterprise Sales', '2026-Q4', 50000.00, 0.00, 50000.00, 1);
