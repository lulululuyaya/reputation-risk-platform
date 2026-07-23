-- M3-A: traceable, idempotent rule-event aggregation. Existing M1 events and relations keep NULL aggregation keys.
ALTER TABLE public_opinion_event
    ADD COLUMN aggregation_key VARCHAR(64) NULL AFTER event_code,
    ADD COLUMN aggregation_fingerprint CHAR(64) NULL AFTER aggregation_key,
    ADD COLUMN representative_content_id BIGINT NULL AFTER event_end_at,
    ADD COLUMN aggregation_basis JSON NULL AFTER representative_content_id,
    ADD UNIQUE KEY uk_public_opinion_event_aggregation_fingerprint (aggregation_key, aggregation_fingerprint),
    ADD KEY idx_public_opinion_event_aggregation_key (aggregation_key, data_version);

ALTER TABLE event_content_relation
    ADD COLUMN aggregation_key VARCHAR(64) NULL AFTER relation_type_code,
    ADD COLUMN aggregation_basis JSON NULL AFTER aggregation_key,
    ADD COLUMN aggregation_primary_content_id BIGINT GENERATED ALWAYS AS (
        IF(is_primary = 1, content_id, NULL)
    ) STORED AFTER is_primary,
    ADD UNIQUE KEY uk_event_relation_aggregation_primary_content (aggregation_key, aggregation_primary_content_id),
    ADD KEY idx_event_content_relation_aggregation_key (aggregation_key, content_id);

CREATE TABLE event_aggregation_run (
    id BIGINT NOT NULL AUTO_INCREMENT,
    trace_id VARCHAR(128) NOT NULL,
    aggregation_key VARCHAR(64) NOT NULL,
    manifest_path VARCHAR(512) NOT NULL,
    manifest_sha256 CHAR(64) NOT NULL,
    process_status VARCHAR(16) NOT NULL,
    input_count INT UNSIGNED NOT NULL DEFAULT 0,
    aggregated_count INT UNSIGNED NOT NULL DEFAULT 0,
    skipped_count INT UNSIGNED NOT NULL DEFAULT 0,
    failed_count INT UNSIGNED NOT NULL DEFAULT 0,
    event_count INT UNSIGNED NOT NULL DEFAULT 0,
    relation_count INT UNSIGNED NOT NULL DEFAULT 0,
    error_message VARCHAR(2048) NULL,
    started_at DATETIME(3) NOT NULL,
    completed_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_aggregation_run_trace (trace_id),
    KEY idx_event_aggregation_run_key_status (aggregation_key, process_status),
    CONSTRAINT chk_event_aggregation_run_status CHECK (process_status IN ('RUNNING', 'SUCCESS', 'FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE event_aggregation_detail (
    id BIGINT NOT NULL AUTO_INCREMENT,
    run_id BIGINT NOT NULL,
    content_id BIGINT NULL,
    process_status VARCHAR(16) NOT NULL,
    reason_code VARCHAR(64) NULL,
    event_id BIGINT NULL,
    match_score DECIMAL(5,4) NULL,
    aggregation_basis JSON NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_aggregation_detail_run_content (run_id, content_id),
    KEY idx_event_aggregation_detail_status (run_id, process_status),
    CONSTRAINT fk_event_aggregation_detail_run FOREIGN KEY (run_id)
        REFERENCES event_aggregation_run (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_event_aggregation_detail_event FOREIGN KEY (event_id)
        REFERENCES public_opinion_event (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_event_aggregation_detail_status CHECK (process_status IN ('AGGREGATED', 'SKIPPED', 'FAILED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
