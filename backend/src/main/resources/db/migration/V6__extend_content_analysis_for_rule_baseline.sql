ALTER TABLE content_analysis
    DROP INDEX uk_content_analysis_content_version,
    ADD COLUMN analysis_key VARCHAR(64) NOT NULL DEFAULT 'legacy-v1' AFTER analysis_version,
    ADD COLUMN rule_set_code VARCHAR(64) NULL AFTER label_version,
    ADD COLUMN rule_set_version INT UNSIGNED NULL AFTER rule_set_code,
    ADD COLUMN rule_source VARCHAR(32) NULL AFTER rule_set_version,
    ADD COLUMN business_category_code VARCHAR(64) NULL AFTER business_topic_code,
    ADD COLUMN issue_code VARCHAR(64) NULL AFTER business_category_code,
    ADD COLUMN current_risk_score DECIMAL(5,2) NULL AFTER issue_code,
    ADD COLUMN potential_risk_score DECIMAL(5,2) NULL AFTER current_risk_score,
    ADD COLUMN potential_risk_level_code VARCHAR(32) NULL AFTER potential_risk_score,
    ADD UNIQUE KEY uk_content_analysis_content_key (content_id, analysis_key),
    ADD KEY idx_content_analysis_rule_key (analysis_key, rule_set_code, rule_set_version),
    ADD CONSTRAINT chk_content_analysis_scores_biz_2a CHECK (
        (current_risk_score IS NULL OR current_risk_score BETWEEN 0 AND 100)
        AND (potential_risk_score IS NULL OR potential_risk_score BETWEEN 0 AND 100)
    );
