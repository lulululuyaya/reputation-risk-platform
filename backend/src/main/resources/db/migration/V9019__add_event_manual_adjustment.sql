-- M8: human event split/merge. Existing events, memberships and risk histories remain immutable/auditable.
ALTER TABLE public_opinion_event
    ADD COLUMN is_active TINYINT(1) NOT NULL DEFAULT 1 AFTER version,
    ADD COLUMN merged_into_event_id BIGINT NULL AFTER is_active,
    ADD KEY idx_public_opinion_event_active_updated (is_active, updated_at DESC, id DESC),
    ADD KEY idx_public_opinion_event_merged_into (merged_into_event_id),
    ADD CONSTRAINT fk_public_opinion_event_merged_into
        FOREIGN KEY (merged_into_event_id) REFERENCES public_opinion_event (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT;

CREATE TABLE event_adjustment_record (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    operation_type VARCHAR(16) NOT NULL,
    source_event_codes_json JSON NOT NULL,
    target_event_code VARCHAR(128) NOT NULL,
    new_event_codes_json JSON NOT NULL,
    moved_content_codes_json JSON NOT NULL,
    before_summary_json JSON NOT NULL,
    after_summary_json JSON NOT NULL,
    reason VARCHAR(1024) NOT NULL,
    operator_user_id VARCHAR(128) NOT NULL,
    operator_role VARCHAR(64) NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    service_version VARCHAR(64) NOT NULL,
    operated_at DATETIME(3) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_adjustment_record_public_id (public_id),
    UNIQUE KEY uk_event_adjustment_record_idempotency (idempotency_key),
    KEY idx_event_adjustment_record_target_time (target_event_code, operated_at DESC, id DESC),
    CONSTRAINT chk_event_adjustment_record_operation CHECK (operation_type IN ('SPLIT', 'MERGE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
