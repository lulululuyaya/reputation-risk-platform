-- Dynamic business records now receive positive 63-bit Snowflake identifiers
-- from the application. Static dictionaries intentionally remain unchanged.
--
-- MySQL does not allow an AUTO_INCREMENT attribute change while a parent key
-- is referenced. Drop and restore the exact inbound foreign keys around the
-- metadata-only primary-key changes; no key values are rewritten.

ALTER TABLE raw_public_opinion
    DROP FOREIGN KEY fk_raw_opinion_publisher;
ALTER TABLE public_opinion_comment
    DROP FOREIGN KEY fk_opinion_comment_content,
    DROP FOREIGN KEY fk_opinion_comment_publisher,
    DROP FOREIGN KEY fk_opinion_comment_parent,
    DROP FOREIGN KEY fk_opinion_comment_root;
ALTER TABLE metric_snapshot
    DROP FOREIGN KEY fk_metric_snapshot_content;
ALTER TABLE event_content_relation
    DROP FOREIGN KEY fk_event_content_relation_event,
    DROP FOREIGN KEY fk_event_content_relation_content;
ALTER TABLE content_propagation_relation
    DROP FOREIGN KEY fk_content_propagation_relation_source,
    DROP FOREIGN KEY fk_content_propagation_relation_target;
ALTER TABLE content_analysis
    DROP FOREIGN KEY fk_content_analysis_content;
ALTER TABLE event_aggregation_detail
    DROP FOREIGN KEY fk_event_aggregation_detail_run,
    DROP FOREIGN KEY fk_event_aggregation_detail_event_on_replace;
ALTER TABLE event_risk_assessment
    DROP FOREIGN KEY fk_event_risk_assessment_event;
-- mock_ground_truth is supplied by the mock-only migration location. It may
-- be present in a local profile, but must not make the core migration fail in
-- a production profile where that table does not exist.
SET @has_mock_ground_truth = (
    SELECT COUNT(*) FROM information_schema.tables
     WHERE table_schema = DATABASE() AND table_name = 'mock_ground_truth'
);
SET @drop_mock_ground_truth_fks = IF(@has_mock_ground_truth = 1,
    'ALTER TABLE mock_ground_truth DROP FOREIGN KEY fk_mock_ground_truth_opinion, DROP FOREIGN KEY fk_mock_ground_truth_event',
    'SELECT 1');
PREPARE drop_mock_ground_truth_fks FROM @drop_mock_ground_truth_fks;
EXECUTE drop_mock_ground_truth_fks;
DEALLOCATE PREPARE drop_mock_ground_truth_fks;

-- A repaired rerun may already have altered ingestion_batch before it reached
-- a referenced parent table. MySQL 8.4 does not support ADD COLUMN IF NOT
-- EXISTS in a multi-action ALTER TABLE, so use guarded dynamic DDL here.
ALTER TABLE ingestion_batch
    MODIFY COLUMN id BIGINT NOT NULL;
SET @add_ingestion_batch_public_id = IF(
    (SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'ingestion_batch' AND column_name = 'public_id') = 0,
    'ALTER TABLE ingestion_batch ADD COLUMN public_id VARCHAR(64) NULL AFTER id',
    'SELECT 1');
PREPARE add_ingestion_batch_public_id FROM @add_ingestion_batch_public_id;
EXECUTE add_ingestion_batch_public_id;
DEALLOCATE PREPARE add_ingestion_batch_public_id;
SET @add_ingestion_batch_public_id_index = IF(
    (SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = DATABASE() AND table_name = 'ingestion_batch' AND index_name = 'uk_ingestion_batch_public_id') = 0,
    'ALTER TABLE ingestion_batch ADD UNIQUE KEY uk_ingestion_batch_public_id (public_id)',
    'SELECT 1');
PREPARE add_ingestion_batch_public_id_index FROM @add_ingestion_batch_public_id_index;
EXECUTE add_ingestion_batch_public_id_index;
DEALLOCATE PREPARE add_ingestion_batch_public_id_index;

ALTER TABLE publisher_account
    MODIFY COLUMN id BIGINT NOT NULL,
    ADD COLUMN public_id VARCHAR(64) NULL AFTER id,
    ADD UNIQUE KEY uk_publisher_account_public_id (public_id);

ALTER TABLE raw_public_opinion
    MODIFY COLUMN id BIGINT NOT NULL,
    ADD COLUMN public_id VARCHAR(64) NULL AFTER id,
    ADD UNIQUE KEY uk_raw_public_opinion_public_id (public_id);

ALTER TABLE public_opinion_comment
    MODIFY COLUMN id BIGINT NOT NULL,
    ADD COLUMN public_id VARCHAR(64) NULL AFTER id,
    ADD UNIQUE KEY uk_public_opinion_comment_public_id (public_id);

ALTER TABLE metric_snapshot
    MODIFY COLUMN id BIGINT NOT NULL,
    ADD COLUMN public_id VARCHAR(64) NULL AFTER id,
    ADD UNIQUE KEY uk_metric_snapshot_public_id (public_id);

ALTER TABLE public_opinion_event
    MODIFY COLUMN id BIGINT NOT NULL;

ALTER TABLE event_content_relation
    MODIFY COLUMN id BIGINT NOT NULL,
    ADD COLUMN public_id VARCHAR(64) NULL AFTER id,
    ADD UNIQUE KEY uk_event_content_relation_public_id (public_id);

ALTER TABLE content_propagation_relation
    MODIFY COLUMN id BIGINT NOT NULL,
    ADD COLUMN public_id VARCHAR(64) NULL AFTER id,
    ADD UNIQUE KEY uk_content_propagation_relation_public_id (public_id);

ALTER TABLE content_analysis
    MODIFY COLUMN id BIGINT NOT NULL,
    ADD COLUMN public_id VARCHAR(64) NULL AFTER id,
    ADD UNIQUE KEY uk_content_analysis_public_id (public_id);

ALTER TABLE event_aggregation_run
    MODIFY COLUMN id BIGINT NOT NULL,
    ADD COLUMN public_id VARCHAR(64) NULL AFTER id,
    ADD UNIQUE KEY uk_event_aggregation_run_public_id (public_id);

ALTER TABLE event_aggregation_detail
    MODIFY COLUMN id BIGINT NOT NULL,
    ADD COLUMN public_id VARCHAR(64) NULL AFTER id,
    ADD UNIQUE KEY uk_event_aggregation_detail_public_id (public_id);

ALTER TABLE event_risk_assessment
    MODIFY COLUMN id BIGINT NOT NULL,
    ADD COLUMN public_id VARCHAR(64) NULL AFTER id,
    ADD UNIQUE KEY uk_event_risk_assessment_public_id (public_id);

ALTER TABLE raw_public_opinion
    ADD CONSTRAINT fk_raw_opinion_publisher
        FOREIGN KEY (publisher_id) REFERENCES publisher_account (id)
        ON DELETE SET NULL ON UPDATE RESTRICT;
ALTER TABLE public_opinion_comment
    ADD CONSTRAINT fk_opinion_comment_content
        FOREIGN KEY (content_id) REFERENCES raw_public_opinion (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_opinion_comment_publisher
        FOREIGN KEY (publisher_id) REFERENCES publisher_account (id)
        ON DELETE SET NULL ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_opinion_comment_parent
        FOREIGN KEY (parent_comment_id) REFERENCES public_opinion_comment (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_opinion_comment_root
        FOREIGN KEY (root_comment_id) REFERENCES public_opinion_comment (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT;
ALTER TABLE metric_snapshot
    ADD CONSTRAINT fk_metric_snapshot_content
        FOREIGN KEY (content_id) REFERENCES raw_public_opinion (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT;
ALTER TABLE event_content_relation
    ADD CONSTRAINT fk_event_content_relation_event
        FOREIGN KEY (event_id) REFERENCES public_opinion_event (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_event_content_relation_content
        FOREIGN KEY (content_id) REFERENCES raw_public_opinion (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT;
ALTER TABLE content_propagation_relation
    ADD CONSTRAINT fk_content_propagation_relation_source
        FOREIGN KEY (source_content_id) REFERENCES raw_public_opinion (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_content_propagation_relation_target
        FOREIGN KEY (target_content_id) REFERENCES raw_public_opinion (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT;
ALTER TABLE content_analysis
    ADD CONSTRAINT fk_content_analysis_content
        FOREIGN KEY (content_id) REFERENCES raw_public_opinion (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT;
ALTER TABLE event_aggregation_detail
    ADD CONSTRAINT fk_event_aggregation_detail_run
        FOREIGN KEY (run_id) REFERENCES event_aggregation_run (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT fk_event_aggregation_detail_event_on_replace
        FOREIGN KEY (event_id) REFERENCES public_opinion_event (id)
        ON DELETE SET NULL ON UPDATE RESTRICT;
ALTER TABLE event_risk_assessment
    ADD CONSTRAINT fk_event_risk_assessment_event
        FOREIGN KEY (event_id) REFERENCES public_opinion_event (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT;
SET @restore_mock_ground_truth_fks = IF(@has_mock_ground_truth = 1,
    'ALTER TABLE mock_ground_truth ADD CONSTRAINT fk_mock_ground_truth_opinion FOREIGN KEY (opinion_id) REFERENCES raw_public_opinion (id) ON DELETE RESTRICT ON UPDATE RESTRICT, ADD CONSTRAINT fk_mock_ground_truth_event FOREIGN KEY (event_id) REFERENCES public_opinion_event (id) ON DELETE RESTRICT ON UPDATE RESTRICT',
    'SELECT 1');
PREPARE restore_mock_ground_truth_fks FROM @restore_mock_ground_truth_fks;
EXECUTE restore_mock_ground_truth_fks;
DEALLOCATE PREPARE restore_mock_ground_truth_fks;
