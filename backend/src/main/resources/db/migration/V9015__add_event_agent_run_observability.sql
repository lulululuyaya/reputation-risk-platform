ALTER TABLE event_agent_run
    ADD COLUMN retry_count TINYINT UNSIGNED NOT NULL DEFAULT 0 AFTER latency_ms,
    ADD COLUMN validation_status VARCHAR(32) NOT NULL DEFAULT 'NOT_APPLICABLE' AFTER retry_count;

ALTER TABLE event_agent_run
    ADD CONSTRAINT chk_event_agent_run_validation_status CHECK (validation_status IN ('PASSED','FAILED','NOT_APPLICABLE'));
