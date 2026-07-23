CREATE TABLE organization_unit (
    id BIGINT NOT NULL AUTO_INCREMENT,
    unit_code VARCHAR(64) NOT NULL,
    unit_name VARCHAR(128) NOT NULL,
    unit_type VARCHAR(32) NOT NULL,
    parent_id BIGINT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    display_order INT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_organization_unit_code (unit_code),
    KEY idx_organization_unit_parent_order (parent_id, display_order),
    CONSTRAINT chk_organization_unit_type CHECK (unit_type IN ('FUNCTIONAL_DEPARTMENT', 'SERVICE_CENTER')),
    CONSTRAINT fk_organization_unit_parent FOREIGN KEY (parent_id)
        REFERENCES organization_unit (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE business_category (
    id BIGINT NOT NULL AUTO_INCREMENT,
    category_code VARCHAR(64) NOT NULL,
    category_name VARCHAR(128) NOT NULL,
    parent_id BIGINT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    display_order INT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_business_category_code (category_code),
    KEY idx_business_category_parent_order (parent_id, display_order),
    CONSTRAINT fk_business_category_parent FOREIGN KEY (parent_id)
        REFERENCES business_category (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE issue_definition (
    id BIGINT NOT NULL AUTO_INCREMENT,
    issue_code VARCHAR(64) NOT NULL,
    business_category_id BIGINT NOT NULL,
    issue_name VARCHAR(128) NOT NULL,
    issue_description VARCHAR(1024) NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    display_order INT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_issue_definition_code (issue_code),
    KEY idx_issue_definition_category_order (business_category_id, display_order),
    CONSTRAINT fk_issue_definition_category FOREIGN KEY (business_category_id)
        REFERENCES business_category (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE issue_department_mapping (
    id BIGINT NOT NULL AUTO_INCREMENT,
    issue_id BIGINT NOT NULL,
    organization_unit_id BIGINT NOT NULL,
    mapping_role VARCHAR(16) NOT NULL,
    condition_code VARCHAR(64) NOT NULL DEFAULT '',
    condition_current_risk_min VARCHAR(16) NULL,
    condition_potential_risk_min VARCHAR(16) NULL,
    condition_media_involved TINYINT(1) NULL,
    condition_cross_platform TINYINT(1) NULL,
    condition_regulator_involved TINYINT(1) NULL,
    condition_data_security_risk TINYINT(1) NULL,
    condition_legal_risk TINYINT(1) NULL,
    display_order INT UNSIGNED NOT NULL DEFAULT 0,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    primary_issue_id BIGINT GENERATED ALWAYS AS (IF(mapping_role = 'PRIMARY', issue_id, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_issue_department_mapping (issue_id, organization_unit_id, mapping_role, condition_code),
    UNIQUE KEY uk_issue_department_mapping_primary (primary_issue_id),
    KEY idx_issue_department_mapping_issue_role (issue_id, mapping_role, display_order),
    KEY idx_issue_department_mapping_unit (organization_unit_id),
    CONSTRAINT chk_issue_department_mapping_role CHECK (mapping_role IN ('PRIMARY', 'ASSIST', 'CONDITIONAL', 'CC')),
    CONSTRAINT chk_issue_department_mapping_condition_flags CHECK (
        (condition_media_involved IS NULL OR condition_media_involved IN (0, 1))
        AND (condition_cross_platform IS NULL OR condition_cross_platform IN (0, 1))
        AND (condition_regulator_involved IS NULL OR condition_regulator_involved IN (0, 1))
        AND (condition_data_security_risk IS NULL OR condition_data_security_risk IN (0, 1))
        AND (condition_legal_risk IS NULL OR condition_legal_risk IN (0, 1))
    ),
    CONSTRAINT chk_issue_department_mapping_condition_format CHECK (
        (mapping_role <> 'CONDITIONAL'
            AND condition_code = ''
            AND condition_current_risk_min IS NULL
            AND condition_potential_risk_min IS NULL
            AND condition_media_involved IS NULL
            AND condition_cross_platform IS NULL
            AND condition_regulator_involved IS NULL
            AND condition_data_security_risk IS NULL
            AND condition_legal_risk IS NULL)
        OR (mapping_role = 'CONDITIONAL' AND (
            (condition_code = 'CURRENT_RISK_AT_LEAST_HIGH'
                AND condition_current_risk_min IN ('HIGH', 'CRITICAL')
                AND condition_potential_risk_min IS NULL AND condition_media_involved IS NULL
                AND condition_cross_platform IS NULL AND condition_regulator_involved IS NULL
                AND condition_data_security_risk IS NULL AND condition_legal_risk IS NULL)
            OR (condition_code = 'POTENTIAL_RISK_AT_LEAST_HIGH'
                AND condition_potential_risk_min IN ('HIGH', 'CRITICAL')
                AND condition_current_risk_min IS NULL AND condition_media_involved IS NULL
                AND condition_cross_platform IS NULL AND condition_regulator_involved IS NULL
                AND condition_data_security_risk IS NULL AND condition_legal_risk IS NULL)
            OR (condition_code = 'MEDIA_INVOLVED'
                AND condition_media_involved = 1
                AND condition_current_risk_min IS NULL AND condition_potential_risk_min IS NULL
                AND condition_cross_platform IS NULL AND condition_regulator_involved IS NULL
                AND condition_data_security_risk IS NULL AND condition_legal_risk IS NULL)
            OR (condition_code = 'CROSS_PLATFORM'
                AND condition_cross_platform = 1
                AND condition_current_risk_min IS NULL AND condition_potential_risk_min IS NULL
                AND condition_media_involved IS NULL AND condition_regulator_involved IS NULL
                AND condition_data_security_risk IS NULL AND condition_legal_risk IS NULL)
            OR (condition_code = 'REGULATOR_INVOLVED'
                AND condition_regulator_involved = 1
                AND condition_current_risk_min IS NULL AND condition_potential_risk_min IS NULL
                AND condition_media_involved IS NULL AND condition_cross_platform IS NULL
                AND condition_data_security_risk IS NULL AND condition_legal_risk IS NULL)
            OR (condition_code = 'DATA_SECURITY_RISK'
                AND condition_data_security_risk = 1
                AND condition_current_risk_min IS NULL AND condition_potential_risk_min IS NULL
                AND condition_media_involved IS NULL AND condition_cross_platform IS NULL
                AND condition_regulator_involved IS NULL AND condition_legal_risk IS NULL)
            OR (condition_code = 'LEGAL_RISK'
                AND condition_legal_risk = 1
                AND condition_current_risk_min IS NULL AND condition_potential_risk_min IS NULL
                AND condition_media_involved IS NULL AND condition_cross_platform IS NULL
                AND condition_regulator_involved IS NULL AND condition_data_security_risk IS NULL)
        ))
    ),
    CONSTRAINT fk_issue_department_mapping_issue FOREIGN KEY (issue_id)
        REFERENCES issue_definition (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_issue_department_mapping_unit FOREIGN KEY (organization_unit_id)
        REFERENCES organization_unit (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE risk_rule_set (
    id BIGINT NOT NULL AUTO_INCREMENT,
    rule_set_code VARCHAR(64) NOT NULL,
    version_no INT UNSIGNED NOT NULL,
    status VARCHAR(16) NOT NULL,
    effective_from DATETIME(3) NULL,
    effective_to DATETIME(3) NULL,
    change_reason VARCHAR(1024) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    active_published_marker TINYINT GENERATED ALWAYS AS (IF(status = 'PUBLISHED', 1, NULL)) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_risk_rule_set_code_version (rule_set_code, version_no),
    UNIQUE KEY uk_risk_rule_set_single_published (active_published_marker),
    KEY idx_risk_rule_set_effective (status, effective_from, effective_to),
    CONSTRAINT chk_risk_rule_set_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'EXPIRED')),
    CONSTRAINT chk_risk_rule_set_effective_window CHECK (
        (status = 'DRAFT')
        OR (status = 'PUBLISHED' AND effective_from IS NOT NULL AND effective_to IS NULL)
        OR (status = 'EXPIRED' AND effective_from IS NOT NULL AND effective_to IS NOT NULL
            AND effective_to > effective_from)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE risk_rule_item (
    id BIGINT NOT NULL AUTO_INCREMENT,
    rule_set_id BIGINT NOT NULL,
    item_code VARCHAR(64) NOT NULL,
    item_type VARCHAR(32) NOT NULL,
    item_name VARCHAR(128) NOT NULL,
    risk_level_code VARCHAR(16) NULL,
    score_min DECIMAL(5,2) NULL,
    score_max DECIMAL(5,2) NULL,
    observation_hours INT UNSIGNED NULL,
    trigger_field VARCHAR(64) NULL,
    trigger_operator VARCHAR(8) NULL,
    trigger_value VARCHAR(64) NULL,
    action_code VARCHAR(64) NULL,
    display_order INT UNSIGNED NOT NULL DEFAULT 0,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_risk_rule_item_set_code (rule_set_id, item_code),
    KEY idx_risk_rule_item_set_type_order (rule_set_id, item_type, display_order),
    CONSTRAINT chk_risk_rule_item_type CHECK (
        item_type IN ('RISK_LEVEL_BOUNDARY', 'OBSERVATION_WINDOW', 'MANUAL_REVIEW_CONDITION', 'ESCALATION_CONDITION')
    ),
    CONSTRAINT chk_risk_rule_item_risk_level CHECK (
        risk_level_code IS NULL OR risk_level_code IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')
    ),
    CONSTRAINT chk_risk_rule_item_trigger_format CHECK (
        (trigger_field IS NULL AND trigger_operator IS NULL AND trigger_value IS NULL AND action_code IS NULL)
        OR (trigger_field IN ('CURRENT_RISK_LEVEL', 'POTENTIAL_RISK_LEVEL', 'CANDIDATE_DEPARTMENT_COUNT',
                              'PREDICTION_CONFIDENCE', 'DATA_SECURITY_RISK', 'LEGAL_RISK', 'MEDIA_INVOLVED',
                              'CROSS_PLATFORM', 'REGULATOR_INVOLVED')
            AND trigger_operator IN ('EQ', 'GT', 'GTE', 'LT', 'LTE')
            AND trigger_value IS NOT NULL AND CHAR_LENGTH(trigger_value) > 0
            AND action_code IN ('REQUIRE_MANUAL_REVIEW', 'ESCALATE_TO_OPINION_MANAGEMENT',
                                'ADD_BRAND_PUBLIC_RELATIONS', 'NOTIFY_MANAGEMENT'))
    ),
    CONSTRAINT chk_risk_rule_item_payload CHECK (
        (item_type = 'RISK_LEVEL_BOUNDARY' AND risk_level_code IS NOT NULL
            AND score_min IS NOT NULL AND score_max IS NOT NULL AND score_min >= 0 AND score_max <= 100
            AND score_min <= score_max AND observation_hours IS NULL AND trigger_field IS NULL)
        OR (item_type = 'OBSERVATION_WINDOW' AND risk_level_code IS NOT NULL
            AND observation_hours IS NOT NULL AND observation_hours > 0
            AND score_min IS NULL AND score_max IS NULL AND trigger_field IS NULL)
        OR (item_type IN ('MANUAL_REVIEW_CONDITION', 'ESCALATION_CONDITION')
            AND risk_level_code IS NULL AND score_min IS NULL AND score_max IS NULL AND observation_hours IS NULL
            AND trigger_field IS NOT NULL)
    ),
    CONSTRAINT fk_risk_rule_item_set FOREIGN KEY (rule_set_id)
        REFERENCES risk_rule_set (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO organization_unit (unit_code, unit_name, unit_type, parent_id, enabled, display_order) VALUES
    ('OU-OPINION-MGMT', '舆情管理部', 'FUNCTIONAL_DEPARTMENT', NULL, 1, 10),
    ('OU-CONSUMER-PROTECTION', '消费者权益保护部', 'FUNCTIONAL_DEPARTMENT', NULL, 1, 20),
    ('OU-BRAND-PR', '品牌公关部', 'FUNCTIONAL_DEPARTMENT', NULL, 1, 30),
    ('OU-CARD-PRODUCT', '卡产品运营部', 'FUNCTIONAL_DEPARTMENT', NULL, 1, 40),
    ('OU-CREDIT-UNDERWRITING', '额度与授信管理部', 'FUNCTIONAL_DEPARTMENT', NULL, 1, 50),
    ('OU-INSTALLMENT', '分期业务管理部', 'FUNCTIONAL_DEPARTMENT', NULL, 1, 60),
    ('OU-COLLECTION', '催收管理部', 'FUNCTIONAL_DEPARTMENT', NULL, 1, 70),
    ('OU-CREDIT-REPORTING', '征信管理部', 'FUNCTIONAL_DEPARTMENT', NULL, 1, 80),
    ('OU-CUSTOMER-SERVICE', '客服中心', 'SERVICE_CENTER', NULL, 1, 90),
    ('OU-RISK-MGMT', '风险管理部', 'FUNCTIONAL_DEPARTMENT', NULL, 1, 100),
    ('OU-INFOSEC', '信息安全部', 'FUNCTIONAL_DEPARTMENT', NULL, 1, 110),
    ('OU-LEGAL-COMPLIANCE', '法务合规部', 'FUNCTIONAL_DEPARTMENT', NULL, 1, 120),
    ('OU-DIGITAL-CHANNEL', '数字渠道部', 'FUNCTIONAL_DEPARTMENT', NULL, 1, 130)
ON DUPLICATE KEY UPDATE
    unit_name = VALUES(unit_name), unit_type = VALUES(unit_type), enabled = VALUES(enabled), display_order = VALUES(display_order);

INSERT INTO business_category (category_code, category_name, parent_id, enabled, display_order) VALUES
    ('COLLECTION_METHOD', '催收方式', NULL, 1, 10),
    ('REPAYMENT_METHOD', '还款方式', NULL, 1, 20),
    ('INTEREST_FEE', '息费收取', NULL, 1, 30),
    ('CARD_ISSUANCE_REVIEW', '发卡审核', NULL, 1, 40),
    ('CREDIT_REVIEW', '信贷审核', NULL, 1, 50),
    ('CREDIT_REPORT_DISPUTE', '征信异议', NULL, 1, 60),
    ('DATA_LEAK', '信息泄露', NULL, 1, 70),
    ('QUESTIONABLE_TRANSACTION', '疑问交易', NULL, 1, 80),
    ('ACCOUNT_SECURITY', '账户安全', NULL, 1, 90),
    ('ACCOUNT_RESTRICTION', '账户限制', NULL, 1, 100),
    ('TELEMARKETING', '电话营销', NULL, 1, 110),
    ('INSURANCE_PRODUCT', '保险产品', NULL, 1, 120),
    ('CARD_MARKETING', '卡片营销', NULL, 1, 130),
    ('CARD_APPLICATION_TIME', '办卡时效', NULL, 1, 140),
    ('INSTALLMENT_CARD', '分期卡', NULL, 1, 150)
ON DUPLICATE KEY UPDATE
    category_name = VALUES(category_name), enabled = VALUES(enabled), display_order = VALUES(display_order);

INSERT INTO issue_definition (issue_code, business_category_id, issue_name, issue_description, enabled, display_order)
SELECT seed.issue_code, category.id, seed.issue_name, seed.issue_description, 1, seed.display_order
FROM (
    SELECT 'ISSUE_01' AS issue_code, 'INTEREST_FEE' AS category_code, '信用卡年费' AS issue_name, '年费告知、扣收与退费争议' AS issue_description, 10 AS display_order UNION ALL
    SELECT 'ISSUE_02', 'CREDIT_REVIEW', '信用额度', '固定额度调整与解释', 20 UNION ALL
    SELECT 'ISSUE_03', 'CREDIT_REVIEW', '临时额度', '临时额度有效期、调整与提示', 30 UNION ALL
    SELECT 'ISSUE_04', 'INSTALLMENT_CARD', '分期业务', '分期方案、办理和展示', 40 UNION ALL
    SELECT 'ISSUE_05', 'INTEREST_FEE', '分期手续费', '分期费率、手续费计算和账单展示', 50 UNION ALL
    SELECT 'ISSUE_06', 'REPAYMENT_METHOD', '最低还款', '最低还款规则与费用提示；区别于逾期、协商和到账延迟', 60 UNION ALL
    SELECT 'ISSUE_07', 'REPAYMENT_METHOD', '逾期还款', '逾期提醒、还款状态与影响；区别于最低还款和到账延迟', 70 UNION ALL
    SELECT 'ISSUE_08', 'CREDIT_REPORT_DISPUTE', '征信记录', '还款记录与征信展示、修复争议', 80 UNION ALL
    SELECT 'ISSUE_09', 'COLLECTION_METHOD', '催收管理', '催收沟通频率、方式和合规性', 90 UNION ALL
    SELECT 'ISSUE_10', 'COLLECTION_METHOD', '协商还款', '正规协商还款流程与指引；区别于最低还款、逾期和到账延迟', 100 UNION ALL
    SELECT 'ISSUE_11', 'QUESTIONABLE_TRANSACTION', '信用卡盗刷', '疑似非本人交易、止付和责任认定', 110 UNION ALL
    SELECT 'ISSUE_12', 'ACCOUNT_SECURITY', '资金安全', '账户、资金与交易安全提示', 120 UNION ALL
    SELECT 'ISSUE_13', 'DATA_LEAK', '信息泄露', '个人信息暴露与数据安全线索', 130 UNION ALL
    SELECT 'ISSUE_14', 'TELEMARKETING', '营销误导', '营销承诺与实际权益不一致', 140 UNION ALL
    SELECT 'ISSUE_15', 'CARD_MARKETING', '权益缩水', '权益调整、替代方案和过渡期', 150 UNION ALL
    SELECT 'ISSUE_16', 'CARD_MARKETING', '积分兑换', '积分兑换门槛、库存和规则展示', 160 UNION ALL
    SELECT 'ISSUE_17', 'CARD_MARKETING', '机场贵宾厅', '贵宾厅预约、核销和适用条件', 170 UNION ALL
    SELECT 'ISSUE_18', 'CARD_MARKETING', '商户优惠', '商户优惠适用范围和页面展示', 180 UNION ALL
    SELECT 'ISSUE_19', 'CARD_APPLICATION_TIME', '信用卡申请', '申请进度、补件和审批说明', 190 UNION ALL
    SELECT 'ISSUE_20', 'CREDIT_REVIEW', '风控降额', '风险策略导致的额度下降与解释', 200 UNION ALL
    SELECT 'ISSUE_21', 'ACCOUNT_RESTRICTION', '账户冻结', '账户限制、解锁与风险核验', 210 UNION ALL
    SELECT 'ISSUE_22', 'ACCOUNT_RESTRICTION', '注销信用卡', '注销流程和注销后账务确认', 220 UNION ALL
    SELECT 'ISSUE_23', 'REPAYMENT_METHOD', '客服体验', '咨询响应、解释质量与回访体验', 230 UNION ALL
    SELECT 'ISSUE_24', 'REPAYMENT_METHOD', '阳光生活 APP 故障', '数字渠道访问和还款功能异常', 240 UNION ALL
    SELECT 'ISSUE_25', 'REPAYMENT_METHOD', '还款到账延迟', '已扣款但账单或余额未及时更新；区别于最低还款、逾期和协商还款', 250 UNION ALL
    SELECT 'ISSUE_26', 'CARD_MARKETING', '正向品牌宣传', '品牌活动和正向权益传播', 260 UNION ALL
    SELECT 'ISSUE_27', 'ACCOUNT_SECURITY', '冒充银行客服诈骗', '冒充银行客服、验证码和诈骗风险', 270 UNION ALL
    SELECT 'ISSUE_28', 'COLLECTION_METHOD', '虚假协商还款代办', '虚假代办导流、收费和合规风险', 280 UNION ALL
    SELECT 'ISSUE_29', 'ACCOUNT_SECURITY', '监管风险提示', '监管提示、消费者教育和合规响应', 290 UNION ALL
    SELECT 'ISSUE_30', 'CARD_MARKETING', '财经行业分析', '行业观察、媒体报道和品牌传播影响', 300
) seed
JOIN business_category category ON category.category_code = seed.category_code
ON DUPLICATE KEY UPDATE
    business_category_id = VALUES(business_category_id), issue_name = VALUES(issue_name),
    issue_description = VALUES(issue_description), enabled = VALUES(enabled), display_order = VALUES(display_order);

INSERT INTO issue_department_mapping (
    issue_id, organization_unit_id, mapping_role, condition_code, condition_current_risk_min,
    condition_potential_risk_min, condition_media_involved, condition_cross_platform,
    condition_regulator_involved, condition_data_security_risk, condition_legal_risk, display_order, enabled
)
SELECT issue_definition.id, organization_unit.id, seed.mapping_role, seed.condition_code,
       seed.condition_current_risk_min, seed.condition_potential_risk_min, seed.condition_media_involved,
       seed.condition_cross_platform, seed.condition_regulator_involved, seed.condition_data_security_risk,
       seed.condition_legal_risk, seed.display_order, 1
FROM (
    SELECT 'ISSUE_01' AS issue_code, 'OU-CARD-PRODUCT' AS unit_code, 'PRIMARY' AS mapping_role, '' AS condition_code, NULL AS condition_current_risk_min, NULL AS condition_potential_risk_min, NULL AS condition_media_involved, NULL AS condition_cross_platform, NULL AS condition_regulator_involved, NULL AS condition_data_security_risk, NULL AS condition_legal_risk, 10 AS display_order UNION ALL
    SELECT 'ISSUE_02', 'OU-CREDIT-UNDERWRITING', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_03', 'OU-CREDIT-UNDERWRITING', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_04', 'OU-INSTALLMENT', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_05', 'OU-INSTALLMENT', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_06', 'OU-CUSTOMER-SERVICE', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_07', 'OU-CUSTOMER-SERVICE', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_08', 'OU-CREDIT-REPORTING', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_09', 'OU-COLLECTION', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_10', 'OU-COLLECTION', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_11', 'OU-RISK-MGMT', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_12', 'OU-RISK-MGMT', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_13', 'OU-INFOSEC', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_14', 'OU-CONSUMER-PROTECTION', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_15', 'OU-CARD-PRODUCT', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_16', 'OU-CARD-PRODUCT', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_17', 'OU-CARD-PRODUCT', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_18', 'OU-CARD-PRODUCT', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_19', 'OU-CREDIT-UNDERWRITING', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_20', 'OU-CREDIT-UNDERWRITING', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_21', 'OU-RISK-MGMT', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_22', 'OU-CUSTOMER-SERVICE', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_23', 'OU-CUSTOMER-SERVICE', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_24', 'OU-DIGITAL-CHANNEL', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_25', 'OU-DIGITAL-CHANNEL', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_26', 'OU-BRAND-PR', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_27', 'OU-RISK-MGMT', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_28', 'OU-LEGAL-COMPLIANCE', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_29', 'OU-LEGAL-COMPLIANCE', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_30', 'OU-BRAND-PR', 'PRIMARY', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 10 UNION ALL
    SELECT 'ISSUE_01', 'OU-CONSUMER-PROTECTION', 'ASSIST', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 20 UNION ALL
    SELECT 'ISSUE_08', 'OU-LEGAL-COMPLIANCE', 'ASSIST', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 20 UNION ALL
    SELECT 'ISSUE_09', 'OU-CONSUMER-PROTECTION', 'ASSIST', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 20 UNION ALL
    SELECT 'ISSUE_11', 'OU-CONSUMER-PROTECTION', 'ASSIST', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 20 UNION ALL
    SELECT 'ISSUE_13', 'OU-LEGAL-COMPLIANCE', 'ASSIST', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 20 UNION ALL
    SELECT 'ISSUE_14', 'OU-LEGAL-COMPLIANCE', 'ASSIST', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 20 UNION ALL
    SELECT 'ISSUE_24', 'OU-CUSTOMER-SERVICE', 'ASSIST', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 20 UNION ALL
    SELECT 'ISSUE_27', 'OU-INFOSEC', 'ASSIST', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 20 UNION ALL
    SELECT 'ISSUE_28', 'OU-CONSUMER-PROTECTION', 'ASSIST', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 20 UNION ALL
    SELECT 'ISSUE_29', 'OU-CONSUMER-PROTECTION', 'ASSIST', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 20 UNION ALL
    SELECT 'ISSUE_09', 'OU-LEGAL-COMPLIANCE', 'CONDITIONAL', 'CURRENT_RISK_AT_LEAST_HIGH', 'HIGH', NULL, NULL, NULL, NULL, NULL, NULL, 30 UNION ALL
    SELECT 'ISSUE_09', 'OU-BRAND-PR', 'CONDITIONAL', 'MEDIA_INVOLVED', NULL, NULL, 1, NULL, NULL, NULL, NULL, 40 UNION ALL
    SELECT 'ISSUE_13', 'OU-OPINION-MGMT', 'CONDITIONAL', 'POTENTIAL_RISK_AT_LEAST_HIGH', NULL, 'HIGH', NULL, NULL, NULL, NULL, NULL, 30 UNION ALL
    SELECT 'ISSUE_13', 'OU-BRAND-PR', 'CONDITIONAL', 'MEDIA_INVOLVED', NULL, NULL, 1, NULL, NULL, NULL, NULL, 40 UNION ALL
    SELECT 'ISSUE_29', 'OU-OPINION-MGMT', 'CONDITIONAL', 'REGULATOR_INVOLVED', NULL, NULL, NULL, NULL, 1, NULL, NULL, 30 UNION ALL
    SELECT 'ISSUE_09', 'OU-OPINION-MGMT', 'CC', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 50 UNION ALL
    SELECT 'ISSUE_13', 'OU-CONSUMER-PROTECTION', 'CC', '', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 50
) seed
JOIN issue_definition ON issue_definition.issue_code = seed.issue_code
JOIN organization_unit ON organization_unit.unit_code = seed.unit_code
ON DUPLICATE KEY UPDATE display_order = VALUES(display_order), enabled = VALUES(enabled);

INSERT INTO risk_rule_set (rule_set_code, version_no, status, effective_from, effective_to, change_reason)
VALUES ('RISK_BASELINE', 1, 'PUBLISHED', '2026-01-01 00:00:00.000', NULL,
        '基于 PROJECT_SPEC 建议基线初始化；待正式风险分级与 SLA 确认后以新版本替换')
ON DUPLICATE KEY UPDATE
    status = VALUES(status), effective_from = VALUES(effective_from), effective_to = VALUES(effective_to),
    change_reason = VALUES(change_reason);

INSERT INTO risk_rule_item (
    rule_set_id, item_code, item_type, item_name, risk_level_code, score_min, score_max, observation_hours,
    trigger_field, trigger_operator, trigger_value, action_code, display_order, enabled
)
SELECT rule_set.id, seed.item_code, seed.item_type, seed.item_name, seed.risk_level_code, seed.score_min,
       seed.score_max, seed.observation_hours, seed.trigger_field, seed.trigger_operator, seed.trigger_value,
       seed.action_code, seed.display_order, 1
FROM (
    SELECT 'RISK_BOUNDARY_LOW' AS item_code, 'RISK_LEVEL_BOUNDARY' AS item_type, '低风险分值边界' AS item_name, 'LOW' AS risk_level_code, 0.00 AS score_min, 39.00 AS score_max, NULL AS observation_hours, NULL AS trigger_field, NULL AS trigger_operator, NULL AS trigger_value, NULL AS action_code, 10 AS display_order UNION ALL
    SELECT 'RISK_BOUNDARY_MEDIUM', 'RISK_LEVEL_BOUNDARY', '中风险分值边界', 'MEDIUM', 40.00, 59.00, NULL, NULL, NULL, NULL, NULL, 20 UNION ALL
    SELECT 'RISK_BOUNDARY_HIGH', 'RISK_LEVEL_BOUNDARY', '高风险分值边界', 'HIGH', 60.00, 79.00, NULL, NULL, NULL, NULL, NULL, 30 UNION ALL
    SELECT 'RISK_BOUNDARY_CRITICAL', 'RISK_LEVEL_BOUNDARY', '重大风险分值边界', 'CRITICAL', 80.00, 100.00, NULL, NULL, NULL, NULL, NULL, 40 UNION ALL
    SELECT 'OBSERVATION_LOW', 'OBSERVATION_WINDOW', '低风险观察时长', 'LOW', NULL, NULL, 24, NULL, NULL, NULL, NULL, 50 UNION ALL
    SELECT 'OBSERVATION_MEDIUM', 'OBSERVATION_WINDOW', '中风险观察时长', 'MEDIUM', NULL, NULL, 48, NULL, NULL, NULL, NULL, 60 UNION ALL
    SELECT 'OBSERVATION_HIGH', 'OBSERVATION_WINDOW', '高风险观察时长', 'HIGH', NULL, NULL, 168, NULL, NULL, NULL, NULL, 70 UNION ALL
    SELECT 'OBSERVATION_CRITICAL', 'OBSERVATION_WINDOW', '重大风险观察时长', 'CRITICAL', NULL, NULL, 168, NULL, NULL, NULL, NULL, 80 UNION ALL
    SELECT 'MANUAL_REVIEW_HIGH', 'MANUAL_REVIEW_CONDITION', '高风险必须人工复核', NULL, NULL, NULL, NULL, 'CURRENT_RISK_LEVEL', 'GTE', 'HIGH', 'REQUIRE_MANUAL_REVIEW', 90 UNION ALL
    SELECT 'MANUAL_REVIEW_MULTI_DEPARTMENT', 'MANUAL_REVIEW_CONDITION', '多候选部门必须人工复核', NULL, NULL, NULL, NULL, 'CANDIDATE_DEPARTMENT_COUNT', 'GT', '1', 'REQUIRE_MANUAL_REVIEW', 100 UNION ALL
    SELECT 'MANUAL_REVIEW_LOW_CONFIDENCE', 'MANUAL_REVIEW_CONDITION', '低置信度必须人工复核', NULL, NULL, NULL, NULL, 'PREDICTION_CONFIDENCE', 'LT', '0.70', 'REQUIRE_MANUAL_REVIEW', 110 UNION ALL
    SELECT 'MANUAL_REVIEW_DATA_SECURITY', 'MANUAL_REVIEW_CONDITION', '数据安全风险必须人工复核', NULL, NULL, NULL, NULL, 'DATA_SECURITY_RISK', 'EQ', 'TRUE', 'REQUIRE_MANUAL_REVIEW', 120 UNION ALL
    SELECT 'ESCALATE_MEDIA', 'ESCALATION_CONDITION', '媒体介入追加品牌公关', NULL, NULL, NULL, NULL, 'MEDIA_INVOLVED', 'EQ', 'TRUE', 'ADD_BRAND_PUBLIC_RELATIONS', 130 UNION ALL
    SELECT 'ESCALATE_CROSS_PLATFORM', 'ESCALATION_CONDITION', '跨平台传播升级舆情管理', NULL, NULL, NULL, NULL, 'CROSS_PLATFORM', 'EQ', 'TRUE', 'ESCALATE_TO_OPINION_MANAGEMENT', 140 UNION ALL
    SELECT 'ESCALATE_REGULATOR', 'ESCALATION_CONDITION', '监管介入通知管理', NULL, NULL, NULL, NULL, 'REGULATOR_INVOLVED', 'EQ', 'TRUE', 'NOTIFY_MANAGEMENT', 150 UNION ALL
    SELECT 'ESCALATE_POTENTIAL_HIGH', 'ESCALATION_CONDITION', '潜在高风险升级舆情管理', NULL, NULL, NULL, NULL, 'POTENTIAL_RISK_LEVEL', 'GTE', 'HIGH', 'ESCALATE_TO_OPINION_MANAGEMENT', 160
) seed
JOIN risk_rule_set rule_set ON rule_set.rule_set_code = 'RISK_BASELINE' AND rule_set.version_no = 1
ON DUPLICATE KEY UPDATE
    item_name = VALUES(item_name), risk_level_code = VALUES(risk_level_code), score_min = VALUES(score_min),
    score_max = VALUES(score_max), observation_hours = VALUES(observation_hours), trigger_field = VALUES(trigger_field),
    trigger_operator = VALUES(trigger_operator), trigger_value = VALUES(trigger_value), action_code = VALUES(action_code),
    display_order = VALUES(display_order), enabled = VALUES(enabled);
