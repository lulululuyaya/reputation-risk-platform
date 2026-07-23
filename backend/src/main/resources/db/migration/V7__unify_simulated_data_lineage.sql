-- Every dynamic record emitted by the mock-data contract carries the same
-- simulated-data lineage.  Static source_platform remains Flyway-owned and
-- deliberately has neither marker: the importer validates it without inserts.
ALTER TABLE publisher_account
    ADD COLUMN data_version VARCHAR(64) NOT NULL DEFAULT 'LEGACY' AFTER is_simulated,
    ADD KEY idx_publisher_account_simulated_version (is_simulated, data_version);

ALTER TABLE raw_public_opinion
    MODIFY COLUMN data_version VARCHAR(64) NOT NULL,
    ADD KEY idx_raw_opinion_simulated_version (is_simulated, data_version);

ALTER TABLE public_opinion_comment
    ADD COLUMN data_version VARCHAR(64) NOT NULL DEFAULT 'LEGACY' AFTER is_simulated,
    ADD KEY idx_opinion_comment_simulated_version (is_simulated, data_version);

ALTER TABLE metric_snapshot
    ADD COLUMN is_simulated TINYINT(1) NOT NULL DEFAULT 0 AFTER view_count,
    ADD COLUMN data_version VARCHAR(64) NOT NULL DEFAULT 'LEGACY' AFTER is_simulated,
    ADD KEY idx_metric_snapshot_simulated_version (is_simulated, data_version);

ALTER TABLE public_opinion_event
    ADD COLUMN data_version VARCHAR(64) NOT NULL DEFAULT 'LEGACY' AFTER is_simulated,
    ADD KEY idx_public_opinion_event_simulated_version (is_simulated, data_version);

ALTER TABLE event_content_relation
    ADD COLUMN is_simulated TINYINT(1) NOT NULL DEFAULT 0 AFTER related_at,
    ADD COLUMN data_version VARCHAR(64) NOT NULL DEFAULT 'LEGACY' AFTER is_simulated,
    ADD KEY idx_event_content_relation_simulated_version (is_simulated, data_version);
