-- =====================================================================
--  Expense Cloud — MySQL initialisation script
--  Corporate Expense Reimbursement & Budget Control System
-- ---------------------------------------------------------------------
--  The application ships with H2 in-memory databases (MODE=MySQL) so it
--  boots with zero external setup. This script reproduces the exact same
--  logical schemas on a real MySQL server for a persistent deployment /
--  grading on MySQL.
--
--  Three logical databases (one per owning microservice):
--    * employee_db  -> service-employee  (t_employee)
--    * budget_db    -> service-budget    (t_department_budget)
--    * claim_db     -> service-claim      (t_expense_claim, t_assistant_chat_message)
--
--  Every table below is owned by exactly one service; services never share
--  tables and never join across databases (data is exchanged over REST/Feign).
--
--  Usage:
--      mysql -u root -p < sql/expense_cloud.sql
--
--  NOTE: the demo passwords below ("123456") are throw-away sample values for
--  local evaluation only — this file contains NO real credentials.
-- =====================================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- =====================================================================
--  Database: employee_db  (service-employee)
-- =====================================================================
CREATE DATABASE IF NOT EXISTS employee_db
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE employee_db;

DROP TABLE IF EXISTS t_employee;

CREATE TABLE t_employee (
    id              BIGINT         NOT NULL AUTO_INCREMENT,
    emp_code        VARCHAR(32)    NOT NULL,
    password        VARCHAR(64)    NOT NULL,
    emp_name        VARCHAR(64)    NOT NULL,
    department_id   BIGINT         NOT NULL,
    department_name VARCHAR(64)    NOT NULL,
    role            VARCHAR(20)    NOT NULL,          -- STAFF | MANAGER
    single_limit    DECIMAL(10, 2) NOT NULL,          -- max amount per single claim
    status          INT            NOT NULL DEFAULT 1, -- 1 = active, 0 = suspended
    PRIMARY KEY (id),
    UNIQUE KEY uk_employee_emp_code (emp_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Seed employees — demo accounts (see README.md)
--   dept 1 = R&D Center, dept 2 = Enterprise Sales
INSERT INTO t_employee
    (emp_code, password, emp_name, department_id, department_name, role, single_limit, status)
VALUES
    ('EMP001', '123456', 'Alice Chen', 1, 'R&D Center',       'STAFF',   2000.00,  1),
    ('EMP002', '123456', 'David Liu',  2, 'Enterprise Sales', 'STAFF',   2000.00,  1),
    ('MGR001', '123456', 'Bob Wang',   1, 'R&D Center',       'MANAGER', 10000.00, 1),
    ('MGR002', '123456', 'Eva Zhang',  2, 'Enterprise Sales', 'MANAGER', 10000.00, 1);

-- =====================================================================
--  Database: budget_db  (service-budget)
-- =====================================================================
CREATE DATABASE IF NOT EXISTS budget_db
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE budget_db;

DROP TABLE IF EXISTS t_department_budget;

CREATE TABLE t_department_budget (
    id               BIGINT         NOT NULL AUTO_INCREMENT,
    department_id    BIGINT         NOT NULL,           -- matches t_employee.department_id
    department_name  VARCHAR(64)    NOT NULL,
    fiscal_quarter   VARCHAR(16)    NOT NULL,           -- e.g. 2026-Q4
    total_budget     DECIMAL(12, 2) NOT NULL,
    used_budget      DECIMAL(12, 2) NOT NULL DEFAULT 0,
    remaining_budget DECIMAL(12, 2) NOT NULL,           -- total_budget - used_budget
    status           INT            NOT NULL DEFAULT 1,  -- 1 = open, 0 = frozen
    PRIMARY KEY (id),
    UNIQUE KEY uk_budget_department (department_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Seed department budgets (dept ids match t_employee.department_id)
INSERT INTO t_department_budget
    (department_id, department_name, fiscal_quarter, total_budget, used_budget, remaining_budget, status)
VALUES
    (1, 'R&D Center',       '2026-Q4', 50000.00, 0.00, 50000.00, 1),
    (2, 'Enterprise Sales', '2026-Q4', 50000.00, 0.00, 50000.00, 1);

-- =====================================================================
--  Database: claim_db  (service-claim)
-- =====================================================================
CREATE DATABASE IF NOT EXISTS claim_db
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE claim_db;

DROP TABLE IF EXISTS t_expense_claim;

CREATE TABLE t_expense_claim (
    id            BIGINT         NOT NULL AUTO_INCREMENT,
    claim_no      VARCHAR(32)    NOT NULL,            -- e.g. CLM202611240001
    employee_id   BIGINT         NOT NULL,            -- submitting employee
    department_id BIGINT         NOT NULL,            -- charged department
    category      VARCHAR(32)    NOT NULL,            -- TRAVEL | HOTEL | CLIENT_MEAL | EQUIPMENT
    amount        DECIMAL(10, 2) NOT NULL,
    description   VARCHAR(255)   NOT NULL,
    status        VARCHAR(20)    NOT NULL,            -- PENDING | APPROVED | REJECTED | CANCELLED
    reject_reason VARCHAR(255)   NULL,                -- audit note on reject / cancel
    attachments   TEXT           NULL,                -- comma-separated receipt URLs
    created_at    TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_claim_claim_no (claim_no),
    KEY idx_claim_employee (employee_id),
    KEY idx_claim_department (department_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Seed expense claims
--   employee_id : 1 = Alice Chen (EMP001, dept 1) ; 2 = David Liu (EMP002, dept 2)
INSERT INTO t_expense_claim
    (claim_no, employee_id, department_id, category, amount, description, status, reject_reason)
VALUES
    ('CLM202611240001', 1, 1, 'TRAVEL',      800.00, 'Taxi and high-speed rail to supplier visit', 'APPROVED', NULL),
    ('CLM202611240002', 1, 1, 'EQUIPMENT',  1500.00, 'Mechanical keyboard and monitor riser',      'PENDING',  NULL),
    ('CLM202611240003', 2, 2, 'CLIENT_MEAL', 420.00, 'Client dinner during contract negotiation',  'APPROVED', NULL);

-- Spend Assistant per-user conversation history.
-- user_id is the authenticated employee id (JWT subject) and is always scoped
-- per user by the application — one user never sees another user's history.
DROP TABLE IF EXISTS t_assistant_chat_message;

CREATE TABLE t_assistant_chat_message (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL,
    role       VARCHAR(16) NOT NULL,           -- user | assistant
    content    TEXT        NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_assistant_chat_user_time (user_id, created_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;

-- =====================================================================
--  End of script
-- =====================================================================
