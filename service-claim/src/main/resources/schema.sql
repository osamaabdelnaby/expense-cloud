-- Expense claim schema (H2 running in MODE=MySQL)
DROP TABLE IF EXISTS t_expense_claim;

CREATE TABLE t_expense_claim (
    id            BIGINT         PRIMARY KEY AUTO_INCREMENT,
    claim_no      VARCHAR(32)    NOT NULL UNIQUE,
    employee_id   BIGINT         NOT NULL,
    department_id BIGINT         NOT NULL,
    category      VARCHAR(32)    NOT NULL,
    amount        DECIMAL(10, 2) NOT NULL,
    description   VARCHAR(255)   NOT NULL,
    status        VARCHAR(20)    NOT NULL,
    reject_reason VARCHAR(255),
    attachments   TEXT,
    created_at    TIMESTAMP      DEFAULT CURRENT_TIMESTAMP
);

-- Spend Assistant per-user conversation history.
-- Idempotent (CREATE ... IF NOT EXISTS) so re-running schema.sql on an already
-- initialised H2 database is a no-op and never wipes existing conversations.
-- user_id is the authenticated employee id taken from the JWT subject, never
-- from the request body.
CREATE TABLE IF NOT EXISTS t_assistant_chat_message (
    id         BIGINT      PRIMARY KEY AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL,
    role       VARCHAR(16) NOT NULL,
    content    TEXT        NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Composite index for fast, chronological, per-user retrieval.
CREATE INDEX IF NOT EXISTS idx_assistant_chat_user_time
    ON t_assistant_chat_message (user_id, created_at, id);
