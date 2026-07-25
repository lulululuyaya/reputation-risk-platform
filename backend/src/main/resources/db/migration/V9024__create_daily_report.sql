CREATE TABLE daily_report (
 id BIGINT NOT NULL, public_id VARCHAR(64) NOT NULL, report_date DATE NOT NULL,
 period_start DATETIME(3) NOT NULL, period_end DATETIME(3) NOT NULL, title VARCHAR(256) NOT NULL,
 status VARCHAR(32) NOT NULL, generation_mode VARCHAR(32) NULL, metrics_json JSON NULL,
 content_json JSON NULL, narrative_text LONGTEXT NULL, model_name VARCHAR(128) NULL,
 prompt_version VARCHAR(64) NULL, generated_at DATETIME(3) NULL, error_code VARCHAR(64) NULL,
 error_message VARCHAR(512) NULL, pdf_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
 pdf_file_name VARCHAR(256) NULL, pdf_storage_path VARCHAR(1024) NULL, pdf_size_bytes BIGINT UNSIGNED NULL,
 pdf_sha256 CHAR(64) NULL, pdf_generated_at DATETIME(3) NULL, pdf_error_code VARCHAR(64) NULL,
 created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
 PRIMARY KEY (id), UNIQUE KEY uk_daily_report_public_id (public_id), UNIQUE KEY uk_daily_report_date (report_date),
 CONSTRAINT chk_daily_report_status CHECK (status IN ('GENERATING','GENERATED','GENERATED_WITH_FALLBACK','FAILED')),
 CONSTRAINT chk_daily_report_mode CHECK (generation_mode IS NULL OR generation_mode IN ('MODEL','TEMPLATE_FALLBACK')),
 CONSTRAINT chk_daily_report_pdf_status CHECK (pdf_status IN ('PENDING','GENERATING','GENERATED','FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE daily_report_generation_audit (
 id BIGINT NOT NULL, report_id BIGINT NOT NULL, action_type VARCHAR(32) NOT NULL,
 trigger_type VARCHAR(16) NOT NULL, operator_id VARCHAR(128) NOT NULL, generation_mode VARCHAR(32) NULL,
 model_attempted TINYINT(1) NOT NULL DEFAULT 0, model_success TINYINT(1) NOT NULL DEFAULT 0,
 error_code VARCHAR(64) NULL, duration_ms BIGINT UNSIGNED NOT NULL, previous_generated_at DATETIME(3) NULL,
 generated_at DATETIME(3) NOT NULL, created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
 PRIMARY KEY (id), KEY idx_daily_report_audit_report (report_id, created_at DESC),
 CONSTRAINT chk_daily_report_audit_trigger CHECK (trigger_type IN ('SCHEDULED','MANUAL')),
 CONSTRAINT fk_daily_report_audit_report FOREIGN KEY (report_id) REFERENCES daily_report (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
