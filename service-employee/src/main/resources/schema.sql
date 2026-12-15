-- Employee schema (H2 running in MODE=MySQL)
DROP TABLE IF EXISTS t_employee;

CREATE TABLE t_employee (
    id              BIGINT       PRIMARY KEY AUTO_INCREMENT,
    emp_code        VARCHAR(32)  NOT NULL UNIQUE,
    password        VARCHAR(64)  NOT NULL,
    emp_name        VARCHAR(64)  NOT NULL,
    department_id   BIGINT       NOT NULL,
    department_name VARCHAR(64)  NOT NULL,
    role            VARCHAR(20)  NOT NULL,
    single_limit    DECIMAL(10, 2) NOT NULL,
    status          INT          DEFAULT 1
);
