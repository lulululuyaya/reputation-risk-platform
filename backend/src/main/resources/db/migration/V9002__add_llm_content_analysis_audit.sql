-- M2: preserve the model execution audit independently from the structured result.
-- Existing rule rows remain valid and receive SUCCESS as their historical status.
ALTER TABLE content_analysis
    ADD COLUMN model_version VARCHAR(128) NULL AFTER model_name,
    ADD COLUMN raw_model_output LONGTEXT NULL AFTER result_json,
    ADD COLUMN analysis_status VARCHAR(32) NOT NULL DEFAULT 'SUCCESS' AFTER raw_model_output,
    ADD COLUMN failure_reason VARCHAR(512) NULL AFTER analysis_status,
    ADD COLUMN attempt_count TINYINT UNSIGNED NOT NULL DEFAULT 1 AFTER failure_reason,
    ADD COLUMN duration_ms BIGINT UNSIGNED NOT NULL DEFAULT 0 AFTER attempt_count,
    ADD KEY idx_content_analysis_key_status (analysis_key, analysis_status);
