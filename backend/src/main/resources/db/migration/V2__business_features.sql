-- Columns and tables the approved FRS needs but the V1 baseline did not carry.
-- The decisions behind them are listed in docs/implementation-decisions.md.

INSERT INTO roles (id, name, description) VALUES
    ('SUPER_ADMIN', 'Quản trị hệ thống', 'Toàn quyền hệ thống'),
    ('LAWYER', 'Luật sư', 'Xử lý lead và hồ sơ được phân công'),
    ('LEGAL_ASSISTANT', 'Trợ lý pháp lý', 'Tiếp nhận lead, lịch hẹn và hồ sơ'),
    ('CONTENT_CREATOR', 'Biên tập nội dung', 'Quản lý nội dung website và SEO');

ALTER TABLE users ADD COLUMN full_name VARCHAR(255) NOT NULL DEFAULT '' AFTER email;

CREATE TABLE password_reset_codes (
    id         CHAR(36)    NOT NULL,
    user_id    CHAR(36)    NOT NULL,
    code_hash  VARCHAR(64) NOT NULL,
    attempts   INT         NOT NULL DEFAULT 0,
    expires_at TIMESTAMP   NOT NULL,
    used_at    TIMESTAMP   NULL,
    created_at TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_password_reset_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE lawyer_profiles
    ADD COLUMN slug VARCHAR(255) NOT NULL AFTER name,
    ADD COLUMN professional_title VARCHAR(255) NULL AFTER slug,
    ADD COLUMN practice_areas VARCHAR(512) NULL AFTER professional_title,
    ADD COLUMN qualifications TEXT NULL AFTER experience,
    ADD CONSTRAINT uq_lawyer_profiles_slug UNIQUE (slug);

ALTER TABLE leads
    ADD COLUMN reference_code VARCHAR(20) NOT NULL AFTER id,
    ADD COLUMN practice_area VARCHAR(50) NULL AFTER issue_description,
    ADD COLUMN preferred_type VARCHAR(50) NULL AFTER practice_area,
    ADD COLUMN urgency VARCHAR(20) NOT NULL DEFAULT 'NORMAL' AFTER preferred_type,
    ADD COLUMN preferred_time VARCHAR(100) NULL AFTER urgency,
    ADD COLUMN lost_reason VARCHAR(500) NULL AFTER status,
    ADD COLUMN consent_at TIMESTAMP NULL AFTER lost_reason,
    ADD CONSTRAINT uq_leads_reference_code UNIQUE (reference_code);

ALTER TABLE appointments ADD COLUMN notes TEXT NULL AFTER location_or_link;

-- A guest may attach a file to the consultation form, so there is no uploading user.
ALTER TABLE documents MODIFY uploaded_by CHAR(36) NULL;

ALTER TABLE services ADD COLUMN category VARCHAR(20) NOT NULL DEFAULT 'PERSONAL' AFTER slug,
    ADD COLUMN summary VARCHAR(500) NULL AFTER category,
    ADD INDEX idx_services_category (category);

ALTER TABLE blogs MODIFY content MEDIUMTEXT NOT NULL,
    ADD COLUMN summary VARCHAR(500) NULL AFTER slug,
    ADD COLUMN published_at TIMESTAMP NULL AFTER is_published;

ALTER TABLE case_studies
    ADD COLUMN background TEXT NOT NULL AFTER slug,
    ADD COLUMN legal_strategy TEXT NOT NULL AFTER challenges,
    ADD COLUMN approved_by CHAR(36) NULL AFTER is_published,
    ADD COLUMN approved_at TIMESTAMP NULL AFTER approved_by,
    ADD CONSTRAINT fk_case_studies_approved_by FOREIGN KEY (approved_by) REFERENCES users (id);

ALTER TABLE seo_metadata
    ADD COLUMN canonical_url VARCHAR(512) NULL AFTER meta_description,
    ADD COLUMN og_title VARCHAR(255) NULL AFTER canonical_url,
    ADD COLUMN og_description TEXT NULL AFTER og_title,
    ADD COLUMN og_image_url VARCHAR(512) NULL AFTER og_description,
    DROP INDEX idx_seo_metadata_target,
    ADD CONSTRAINT uq_seo_metadata_target UNIQUE (target_type, target_id);

-- Images shown on the public website (portraits, cover images).
CREATE TABLE media (
    id          CHAR(36)     NOT NULL,
    storage_key VARCHAR(255) NOT NULL,
    mime_type   VARCHAR(100) NOT NULL,
    size_bytes  BIGINT       NOT NULL,
    uploaded_by CHAR(36)     NOT NULL,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_media_uploaded_by FOREIGN KEY (uploaded_by) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE notifications
    ADD COLUMN link VARCHAR(255) NULL AFTER message,
    ADD INDEX idx_notifications_user_created (user_id, created_at);

-- Failed logins have no user; previous/new values are confirmed attributes of FR-AUDIT-001.
ALTER TABLE audit_logs MODIFY user_id CHAR(36) NULL,
    ADD COLUMN previous_value TEXT NULL AFTER entity_id,
    ADD COLUMN new_value TEXT NULL AFTER previous_value,
    ADD INDEX idx_audit_logs_created_at (created_at);
