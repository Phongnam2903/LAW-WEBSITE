-- Client portal, deadlines, invoices, two-factor sign-in, reminders and AI feedback.
-- The decisions behind them are listed in docs/implementation-decisions.md.

ALTER TABLE users
    ADD COLUMN totp_secret VARCHAR(255) NULL AFTER password_hash,
    ADD COLUMN totp_enabled_at TIMESTAMP NULL AFTER totp_secret,
    ADD COLUMN totp_last_step BIGINT NOT NULL DEFAULT 0 AFTER totp_enabled_at;

CREATE TABLE recovery_codes (
    id         CHAR(36)    NOT NULL,
    user_id    CHAR(36)    NOT NULL,
    code_hash  VARCHAR(64) NOT NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_recovery_codes_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE appointments
    ADD COLUMN duration_minutes INT NOT NULL DEFAULT 60 AFTER scheduled_at,
    ADD COLUMN reminded_at TIMESTAMP NULL AFTER notes;

-- Off until staff confirm that the lead's email really belongs to the client.
ALTER TABLE cases ADD COLUMN portal_enabled BOOLEAN NOT NULL DEFAULT 0 AFTER status;

ALTER TABLE documents ADD COLUMN client_visible BOOLEAN NOT NULL DEFAULT 0 AFTER size_bytes;
-- Files without an uploading user came from the client in the first place.
UPDATE documents SET client_visible = 1 WHERE uploaded_by IS NULL;

CREATE TABLE case_tasks (
    id             CHAR(36)     NOT NULL,
    case_id        CHAR(36)     NOT NULL,
    kind           VARCHAR(20)  NOT NULL,
    title          VARCHAR(255) NOT NULL,
    due_at         TIMESTAMP    NOT NULL,
    assigned_to    CHAR(36)     NOT NULL,
    client_visible BOOLEAN      NOT NULL DEFAULT 0,
    completed_at   TIMESTAMP    NULL,
    reminder_stage INT          NOT NULL DEFAULT 0,
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_case_tasks_case FOREIGN KEY (case_id) REFERENCES cases (id),
    CONSTRAINT fk_case_tasks_assigned_to FOREIGN KEY (assigned_to) REFERENCES users (id),
    INDEX idx_case_tasks_open (completed_at, due_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE case_messages (
    id         CHAR(36)  NOT NULL,
    case_id    CHAR(36)  NOT NULL,
    author_id  CHAR(36)  NULL COMMENT 'NULL: written by the client',
    content    TEXT      NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_case_messages_case FOREIGN KEY (case_id) REFERENCES cases (id),
    CONSTRAINT fk_case_messages_author FOREIGN KEY (author_id) REFERENCES users (id),
    INDEX idx_case_messages_created (case_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE invoices (
    id          CHAR(36)     NOT NULL,
    case_id     CHAR(36)     NOT NULL,
    code        VARCHAR(20)  NOT NULL,
    description VARCHAR(500) NOT NULL,
    amount      BIGINT       NOT NULL COMMENT 'VND',
    due_date    DATE         NULL,
    status      VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    sent_at     TIMESTAMP    NULL,
    paid_at     TIMESTAMP    NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_invoices_code UNIQUE (code),
    CONSTRAINT fk_invoices_case FOREIGN KEY (case_id) REFERENCES cases (id),
    INDEX idx_invoices_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE portal_codes (
    id         CHAR(36)     NOT NULL,
    email      VARCHAR(255) NOT NULL,
    code_hash  VARCHAR(64)  NOT NULL,
    attempts   INT          NOT NULL DEFAULT 0,
    expires_at TIMESTAMP    NOT NULL,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_portal_codes_email (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE portal_sessions (
    id         CHAR(36)     NOT NULL,
    email      VARCHAR(255) NOT NULL,
    token_hash VARCHAR(64)  NOT NULL,
    expires_at TIMESTAMP    NOT NULL,
    created_at TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_portal_sessions_token UNIQUE (token_hash)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE chat_feedback (
    id         CHAR(36)      NOT NULL,
    helpful    BOOLEAN       NOT NULL,
    question   TEXT          NOT NULL,
    answer     MEDIUMTEXT    NOT NULL,
    comment    VARCHAR(1000) NULL,
    reviewed   BOOLEAN       NOT NULL DEFAULT 0,
    created_at TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_chat_feedback_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
