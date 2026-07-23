CREATE TABLE ingestion_batch (
    id BIGINT NOT NULL AUTO_INCREMENT,
    batch_code VARCHAR(64) NOT NULL,
    batch_type VARCHAR(32) NOT NULL,
    status VARCHAR(16) NOT NULL,
    manifest_sha256 CHAR(64) NOT NULL,
    source_record_count INT UNSIGNED NOT NULL DEFAULT 0,
    imported_record_count INT UNSIGNED NOT NULL DEFAULT 0,
    failed_record_count INT UNSIGNED NOT NULL DEFAULT 0,
    started_at DATETIME(3) NULL,
    completed_at DATETIME(3) NULL,
    error_message VARCHAR(2048) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_ingestion_batch_code (batch_code),
    KEY idx_ingestion_batch_type_status (batch_type, status),
    CONSTRAINT chk_ingestion_batch_type CHECK (batch_type IN ('MOCK_DATA', 'FILE_IMPORT', 'STREAM_REPLAY', 'API_IMPORT')),
    CONSTRAINT chk_ingestion_batch_status CHECK (status IN ('RUNNING', 'SUCCESS', 'FAILED')),
    CONSTRAINT chk_ingestion_batch_counts CHECK (
        source_record_count >= 0 AND imported_record_count >= 0 AND failed_record_count >= 0
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE content_propagation_relation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    source_content_id BIGINT NOT NULL,
    target_content_id BIGINT NOT NULL,
    relation_type_code VARCHAR(64) NOT NULL,
    related_at DATETIME(3) NOT NULL,
    is_simulated TINYINT(1) NOT NULL DEFAULT 0,
    data_version VARCHAR(64) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_content_propagation_relation (source_content_id, target_content_id, relation_type_code),
    KEY idx_content_propagation_relation_target (target_content_id),
    KEY idx_content_propagation_relation_simulated_version (is_simulated, data_version),
    CONSTRAINT chk_content_propagation_relation_distinct CHECK (source_content_id <> target_content_id),
    CONSTRAINT fk_content_propagation_relation_source FOREIGN KEY (source_content_id)
        REFERENCES raw_public_opinion (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_content_propagation_relation_target FOREIGN KEY (target_content_id)
        REFERENCES raw_public_opinion (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
