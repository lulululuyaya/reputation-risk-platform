-- V3 is immutable history. This migration retires its unconfirmed demonstration seeds and
-- upgrades the shared master-data tables to the BIZ-1 contract.

ALTER TABLE organization_unit DROP CHECK chk_organization_unit_type;
UPDATE organization_unit
SET enabled = 0,
    unit_type = CASE unit_type
        WHEN 'SERVICE_CENTER' THEN 'OPERATING_INSTITUTION'
        ELSE 'MIDDLE_DEPARTMENT'
    END;
ALTER TABLE organization_unit
    ADD CONSTRAINT chk_organization_unit_type_biz_1 CHECK (
        unit_type IN ('FRONT_DEPARTMENT', 'MIDDLE_DEPARTMENT', 'BACK_DEPARTMENT', 'OPERATING_INSTITUTION')
    );

ALTER TABLE issue_definition
    ADD COLUMN manual_review_required TINYINT(1) NOT NULL DEFAULT 0 AFTER issue_description;
UPDATE issue_definition SET enabled = 0;

ALTER TABLE issue_department_mapping
    ADD COLUMN issue_definition_id BIGINT NULL AFTER issue_id,
    ADD COLUMN relation_type VARCHAR(16) NULL AFTER mapping_role,
    ADD COLUMN condition_params JSON NULL AFTER condition_code;
ALTER TABLE issue_department_mapping DROP CHECK chk_issue_department_mapping_condition_format;
UPDATE issue_department_mapping
SET issue_definition_id = issue_id,
    relation_type = mapping_role,
    condition_code = CASE condition_code
        WHEN 'CURRENT_RISK_AT_LEAST_HIGH' THEN 'RISK_AT_LEAST_HIGH'
        WHEN 'POTENTIAL_RISK_AT_LEAST_HIGH' THEN 'RISK_AT_LEAST_HIGH'
        WHEN 'CROSS_PLATFORM' THEN 'CROSS_PLATFORM_SPREAD'
        WHEN 'REGULATOR_INVOLVED' THEN 'REGULATORY_INVOLVED'
        WHEN 'DATA_SECURITY_RISK' THEN 'CONSUMER_RIGHTS_RISK'
        ELSE condition_code
    END,
    condition_params = CASE
        WHEN condition_code IN ('CURRENT_RISK_AT_LEAST_HIGH', 'POTENTIAL_RISK_AT_LEAST_HIGH')
            THEN JSON_OBJECT('minimumRiskLevel', COALESCE(condition_current_risk_min, condition_potential_risk_min))
        WHEN condition_code = '' THEN NULL
        ELSE JSON_OBJECT()
    END,
    enabled = 0;
ALTER TABLE issue_department_mapping
    MODIFY COLUMN issue_definition_id BIGINT NOT NULL,
    MODIFY COLUMN relation_type VARCHAR(16) NOT NULL,
    ADD KEY idx_issue_department_mapping_definition_relation (issue_definition_id, relation_type, display_order),
    ADD CONSTRAINT fk_issue_department_mapping_definition_biz_1 FOREIGN KEY (issue_definition_id)
        REFERENCES issue_definition (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    ADD CONSTRAINT chk_issue_department_mapping_relation_biz_1 CHECK (
        relation_type IN ('PRIMARY', 'ASSIST', 'CONDITIONAL', 'CC')
    ),
    ADD CONSTRAINT chk_issue_department_mapping_condition_biz_1 CHECK (
        enabled = 0 OR (
            (relation_type IN ('PRIMARY', 'ASSIST', 'CC') AND condition_code IS NULL AND condition_params IS NULL)
            OR (relation_type = 'CONDITIONAL' AND (
                (condition_code = 'RISK_AT_LEAST_HIGH' AND JSON_TYPE(condition_params) = 'OBJECT'
                    AND JSON_UNQUOTE(JSON_EXTRACT(condition_params, '$.minimumRiskLevel')) IN ('HIGH', 'CRITICAL'))
                OR (condition_code IN ('MEDIA_INVOLVED', 'REGULATORY_INVOLVED', 'LEGAL_RISK',
                                       'CONSUMER_RIGHTS_RISK', 'CROSS_PLATFORM_SPREAD')
                    AND JSON_TYPE(condition_params) = 'OBJECT' AND JSON_LENGTH(condition_params) = 0)
            ))
        )
    );
ALTER TABLE issue_department_mapping
    ADD COLUMN active_primary_issue_definition_id BIGINT GENERATED ALWAYS AS (
        IF(enabled = 1 AND relation_type = 'PRIMARY', issue_definition_id, NULL)
    ) STORED,
    ADD UNIQUE KEY uk_issue_department_mapping_active_primary_biz_1 (active_primary_issue_definition_id);

ALTER TABLE risk_rule_set
    ADD COLUMN rule_source VARCHAR(32) NOT NULL DEFAULT 'DEMO_BASELINE' AFTER status,
    ADD COLUMN created_by VARCHAR(128) NULL AFTER change_reason,
    ADD COLUMN reviewed_by VARCHAR(128) NULL AFTER created_by,
    ADD CONSTRAINT chk_risk_rule_set_source_biz_1 CHECK (rule_source IN ('DEMO_BASELINE', 'BUSINESS_CONFIRMED'));
UPDATE risk_rule_set
SET status = 'DRAFT', rule_source = 'DEMO_BASELINE',
    change_reason = CONCAT('Superseded by BIZ-1 DEMO_BASELINE. ', change_reason);
UPDATE risk_rule_item SET enabled = 0;

INSERT INTO issue_definition (issue_code, business_category_id, issue_name, issue_description, manual_review_required, enabled, display_order)
SELECT seed.issue_code, category.id, seed.issue_name, seed.issue_description, 0, 1, seed.display_order
FROM (
    SELECT 'REPAYMENT_POLICY_DISPUTE' AS issue_code, '还款规则争议' AS issue_name,
           '还款规则、资金处理或资产管理相关争议。' AS issue_description, 10 AS display_order
    UNION ALL
    SELECT 'REPAYMENT_CHANNEL_FAILURE', '还款渠道异常',
           '还款入口、渠道、操作或系统异常。', 20
) seed
JOIN business_category category ON category.category_code = 'REPAYMENT_METHOD'
ON DUPLICATE KEY UPDATE
    business_category_id = VALUES(business_category_id), issue_name = VALUES(issue_name),
    issue_description = VALUES(issue_description), manual_review_required = VALUES(manual_review_required),
    enabled = VALUES(enabled), display_order = VALUES(display_order);

INSERT INTO risk_rule_set (rule_set_code, version_no, status, rule_source, effective_from, effective_to,
                            change_reason, created_by, reviewed_by)
VALUES ('DEMO_BASELINE_RISK', 1, 'PUBLISHED', 'DEMO_BASELINE', '2026-01-01 00:00:00.000', NULL,
        '仅用于当前 Demo，尚未经过业务部门正式确认。', 'SYSTEM_SEED', NULL);

CREATE TABLE risk_level_config (
    id BIGINT NOT NULL AUTO_INCREMENT,
    rule_set_id BIGINT NOT NULL,
    risk_level VARCHAR(16) NOT NULL,
    min_score DECIMAL(5,2) NOT NULL,
    max_score DECIMAL(5,2) NOT NULL,
    observation_hours INT UNSIGNED NOT NULL,
    manual_review_required TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_risk_level_config_set_level (rule_set_id, risk_level),
    CONSTRAINT chk_risk_level_config_level CHECK (risk_level IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_risk_level_config_range CHECK (min_score >= 0 AND max_score <= 100 AND min_score <= max_score),
    CONSTRAINT chk_risk_level_config_review CHECK (manual_review_required IN (0, 1)),
    CONSTRAINT fk_risk_level_config_set FOREIGN KEY (rule_set_id)
        REFERENCES risk_rule_set (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE risk_trigger_rule (
    id BIGINT NOT NULL AUTO_INCREMENT,
    rule_set_id BIGINT NOT NULL,
    trigger_code VARCHAR(64) NOT NULL,
    score_delta DECIMAL(5,2) NOT NULL DEFAULT 0,
    forced_min_level VARCHAR(16) NULL,
    manual_review_required TINYINT(1) NOT NULL DEFAULT 0,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_risk_trigger_rule_set_code (rule_set_id, trigger_code),
    CONSTRAINT chk_risk_trigger_rule_code CHECK (trigger_code IN ('MEDIA_INVOLVED', 'REGULATORY_INVOLVED', 'LEGAL_RISK',
        'CONSUMER_RIGHTS_RISK', 'CROSS_PLATFORM_SPREAD', 'RAPID_GROWTH', 'SECONDARY_OUTBREAK')),
    CONSTRAINT chk_risk_trigger_rule_level CHECK (forced_min_level IS NULL OR forced_min_level IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_risk_trigger_rule_flags CHECK (manual_review_required IN (0, 1) AND enabled IN (0, 1)),
    CONSTRAINT fk_risk_trigger_rule_set FOREIGN KEY (rule_set_id)
        REFERENCES risk_rule_set (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO risk_level_config (rule_set_id, risk_level, min_score, max_score, observation_hours, manual_review_required)
SELECT rule_set.id, seed.risk_level, seed.min_score, seed.max_score, seed.observation_hours, seed.manual_review_required
FROM (
    SELECT 'LOW' AS risk_level, 0.00 AS min_score, 39.00 AS max_score, 24 AS observation_hours, 0 AS manual_review_required
    UNION ALL SELECT 'MEDIUM', 40.00, 59.00, 72, 0
    UNION ALL SELECT 'HIGH', 60.00, 79.00, 168, 1
    UNION ALL SELECT 'CRITICAL', 80.00, 100.00, 168, 1
) seed
JOIN risk_rule_set rule_set ON rule_set.rule_set_code = 'DEMO_BASELINE_RISK' AND rule_set.version_no = 1;

INSERT INTO risk_trigger_rule (rule_set_id, trigger_code, score_delta, forced_min_level, manual_review_required, enabled)
SELECT rule_set.id, seed.trigger_code, 0.00, NULL, 0, 1
FROM (
    SELECT 'MEDIA_INVOLVED' AS trigger_code UNION ALL SELECT 'REGULATORY_INVOLVED' UNION ALL SELECT 'LEGAL_RISK'
    UNION ALL SELECT 'CONSUMER_RIGHTS_RISK' UNION ALL SELECT 'CROSS_PLATFORM_SPREAD'
    UNION ALL SELECT 'RAPID_GROWTH' UNION ALL SELECT 'SECONDARY_OUTBREAK'
) seed
JOIN risk_rule_set rule_set ON rule_set.rule_set_code = 'DEMO_BASELINE_RISK' AND rule_set.version_no = 1;
