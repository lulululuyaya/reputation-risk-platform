ALTER TABLE mock_ground_truth
    MODIFY COLUMN id BIGINT NOT NULL,
    ADD COLUMN public_id VARCHAR(64) NULL AFTER id,
    ADD UNIQUE KEY uk_mock_ground_truth_public_id (public_id);
