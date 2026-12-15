-- Seed employees
-- dept 1 = R&D Center, dept 2 = Enterprise Sales
-- role   : STAFF | MANAGER
-- status : 1 = active, 0 = suspended
INSERT INTO t_employee (emp_code, password, emp_name, department_id, department_name, role, single_limit, status) VALUES
    ('EMP001', '123456', 'Alice Chen', 1, 'R&D Center',       'STAFF',   2000.00,  1),
    ('EMP002', '123456', 'David Liu',  2, 'Enterprise Sales', 'STAFF',   2000.00,  1),
    ('MGR001', '123456', 'Bob Wang',   1, 'R&D Center',       'MANAGER', 10000.00, 1),
    ('MGR002', '123456', 'Eva Zhang',  2, 'Enterprise Sales', 'MANAGER', 10000.00, 1);
