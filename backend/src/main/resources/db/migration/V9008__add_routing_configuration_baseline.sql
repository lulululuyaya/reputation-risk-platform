-- M5-A routing configuration.  It deliberately contains no operational department seed:
-- the approved business-category workbook has not yet been supplied to the repository.

CREATE TABLE routing_rule_set (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    rule_set_code VARCHAR(64) NOT NULL,
    version_no INT UNSIGNED NOT NULL,
    status VARCHAR(16) NOT NULL,
    rule_source VARCHAR(32) NOT NULL,
    source_reference VARCHAR(256) NULL,
    effective_from DATETIME(3) NULL,
    effective_to DATETIME(3) NULL,
    change_reason VARCHAR(1024) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    active_published_marker TINYINT GENERATED ALWAYS AS (IF(status = 'PUBLISHED', 1, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_routing_rule_set_public_id (public_id),
    UNIQUE KEY uk_routing_rule_set_code_version (rule_set_code, version_no),
    UNIQUE KEY uk_routing_rule_set_single_published (active_published_marker),
    KEY idx_routing_rule_set_effective (status, effective_from, effective_to),
    CONSTRAINT chk_routing_rule_set_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'EXPIRED')),
    CONSTRAINT chk_routing_rule_set_source CHECK (rule_source IN ('DEMO_BASELINE', 'BUSINESS_CONFIRMED')),
    CONSTRAINT chk_routing_rule_set_window CHECK (
        (status = 'DRAFT') OR
        (status = 'PUBLISHED' AND effective_from IS NOT NULL AND effective_to IS NULL) OR
        (status = 'EXPIRED' AND effective_from IS NOT NULL AND effective_to IS NOT NULL AND effective_to > effective_from)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE issue_department_mapping
    ADD COLUMN routing_rule_set_id BIGINT NULL AFTER issue_definition_id,
    ADD COLUMN priority INT UNSIGNED NOT NULL DEFAULT 100 AFTER relation_type,
    ADD COLUMN rule_source VARCHAR(32) NOT NULL DEFAULT 'DEMO_BASELINE' AFTER priority,
    ADD COLUMN source_reference VARCHAR(256) NULL AFTER rule_source,
    ADD KEY idx_issue_department_mapping_routing_set (routing_rule_set_id, enabled, priority),
    ADD CONSTRAINT chk_issue_department_mapping_routing_source CHECK (rule_source IN ('DEMO_BASELINE', 'BUSINESS_CONFIRMED')),
    ADD CONSTRAINT fk_issue_department_mapping_routing_set FOREIGN KEY (routing_rule_set_id)
        REFERENCES routing_rule_set (id) ON DELETE RESTRICT ON UPDATE RESTRICT;

CREATE TABLE escalation_rule (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    routing_rule_set_id BIGINT NOT NULL,
    rule_code VARCHAR(64) NOT NULL,
    rule_name VARCHAR(128) NOT NULL,
    condition_type VARCHAR(32) NOT NULL,
    condition_params JSON NOT NULL,
    action_code VARCHAR(32) NOT NULL,
    target_organization_unit_id BIGINT NULL,
    priority INT UNSIGNED NOT NULL DEFAULT 100,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    rule_source VARCHAR(32) NOT NULL,
    source_reference VARCHAR(256) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_escalation_rule_public_id (public_id),
    UNIQUE KEY uk_escalation_rule_set_code (routing_rule_set_id, rule_code),
    KEY idx_escalation_rule_set_enabled_priority (routing_rule_set_id, enabled, priority, id),
    KEY idx_escalation_rule_target_unit (target_organization_unit_id),
    CONSTRAINT chk_escalation_rule_condition CHECK (condition_type IN (
        'CURRENT_RISK_AT_LEAST', 'POTENTIAL_RISK_AT_LEAST', 'SENSITIVE_TAG_ANY',
        'CROSS_PLATFORM', 'MEDIA_INVOLVED', 'KOL_INVOLVED'
    )),
    CONSTRAINT chk_escalation_rule_action CHECK (action_code IN ('ADD_ASSIST', 'ADD_CONDITIONAL', 'REQUIRE_MANUAL_REVIEW')),
    CONSTRAINT chk_escalation_rule_source CHECK (rule_source IN ('DEMO_BASELINE', 'BUSINESS_CONFIRMED')),
    CONSTRAINT chk_escalation_rule_target CHECK (
        (action_code = 'REQUIRE_MANUAL_REVIEW' AND target_organization_unit_id IS NULL) OR
        (action_code IN ('ADD_ASSIST', 'ADD_CONDITIONAL') AND target_organization_unit_id IS NOT NULL)
    ),
    CONSTRAINT chk_escalation_rule_enabled CHECK (enabled IN (0, 1)),
    CONSTRAINT fk_escalation_rule_set FOREIGN KEY (routing_rule_set_id)
        REFERENCES routing_rule_set (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_escalation_rule_target_unit FOREIGN KEY (target_organization_unit_id)
        REFERENCES organization_unit (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
