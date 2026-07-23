CREATE TABLE admin_configuration_draft (
 id BIGINT NOT NULL, public_id VARCHAR(64) NOT NULL, configuration_type VARCHAR(32) NOT NULL,
 status VARCHAR(16) NOT NULL, base_version VARCHAR(64) NULL, payload_json JSON NOT NULL,
 source_type VARCHAR(32) NOT NULL DEFAULT 'MANUAL', source_file_hash VARCHAR(128) NULL,
 change_reason VARCHAR(1024) NOT NULL, created_by VARCHAR(128) NOT NULL, validated_by VARCHAR(128) NULL,
 published_by VARCHAR(128) NULL, created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3), validated_at DATETIME(3) NULL, published_at DATETIME(3) NULL,
 PRIMARY KEY(id), UNIQUE KEY uk_admin_config_draft_public(public_id), KEY idx_admin_config_draft_type_status(configuration_type,status),
 CONSTRAINT chk_admin_config_draft_status CHECK(status IN ('DRAFT','VALIDATED','PUBLISHED','RETIRED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE admin_configuration_audit (
 id BIGINT NOT NULL, public_id VARCHAR(64) NOT NULL, draft_id BIGINT NULL, configuration_type VARCHAR(32) NOT NULL,
 operation_type VARCHAR(32) NOT NULL, operator_user_id VARCHAR(128) NOT NULL, operation_reason VARCHAR(1024) NULL,
 before_json JSON NULL, after_json JSON NULL, success TINYINT(1) NOT NULL, import_batch VARCHAR(128) NULL, created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 PRIMARY KEY(id), UNIQUE KEY uk_admin_config_audit_public(public_id), KEY idx_admin_config_audit_query(configuration_type,operation_type,created_at),
 CONSTRAINT fk_admin_config_audit_draft FOREIGN KEY(draft_id) REFERENCES admin_configuration_draft(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
