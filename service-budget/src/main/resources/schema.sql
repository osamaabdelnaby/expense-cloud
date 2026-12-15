-- Department budget schema (H2 running in MODE=MySQL)
DROP TABLE IF EXISTS t_department_budget;

CREATE TABLE t_department_budget (
    id               BIGINT        PRIMARY KEY AUTO_INCREMENT,
    department_id    BIGINT        NOT NULL UNIQUE,
    department_name  VARCHAR(64)   NOT NULL,
    fiscal_quarter   VARCHAR(16)   NOT NULL,
    total_budget     DECIMAL(12, 2) NOT NULL,
    used_budget      DECIMAL(12, 2) NOT NULL DEFAULT 0,
    remaining_budget DECIMAL(12, 2) NOT NULL,
    status           INT           DEFAULT 1
);
