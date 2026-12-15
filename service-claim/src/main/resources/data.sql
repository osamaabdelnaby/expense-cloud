-- Seed expense claims
-- employee_id : 1 = Alice Chen (EMP001, dept 1) ; 2 = David Liu (EMP002, dept 2)
-- category    : TRAVEL | HOTEL | CLIENT_MEAL | EQUIPMENT
-- status      : PENDING | APPROVED | REJECTED | CANCELLED
INSERT INTO t_expense_claim (claim_no, employee_id, department_id, category, amount, description, status, reject_reason) VALUES
    ('CLM202611240001', 1, 1, 'TRAVEL',      800.00,  'Taxi and high-speed rail to supplier visit', 'APPROVED',       NULL),
    ('CLM202611240002', 1, 1, 'EQUIPMENT',  1500.00,  'Mechanical keyboard and monitor riser',      'PENDING',        NULL),
    ('CLM202611240003', 2, 2, 'CLIENT_MEAL', 420.00,  'Client dinner during contract negotiation',  'APPROVED',       NULL);
