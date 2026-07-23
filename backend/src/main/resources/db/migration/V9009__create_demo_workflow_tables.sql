-- Demo Fast Track operational records. These tables are additive and never rewrite
-- M2 analyses, M3 event membership, or M4 assessment history.

CREATE TABLE event_demo_state (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    event_id BIGINT NOT NULL,
    workflow_status VARCHAR(16) NOT NULL,
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_demo_state_public_id (public_id),
    UNIQUE KEY uk_event_demo_state_event (event_id),
    CONSTRAINT chk_event_demo_state_status CHECK (workflow_status IN ('NEW','ANALYZED','REVIEW','ROUTED','PROCESSING','OBSERVING','CLOSED','REOPENED')),
    CONSTRAINT fk_event_demo_state_event FOREIGN KEY (event_id) REFERENCES public_opinion_event (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE event_manual_review (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    event_id BIGINT NOT NULL,
    model_current_risk_level VARCHAR(16) NULL,
    model_potential_risk_level VARCHAR(16) NULL,
    manual_current_risk_level VARCHAR(16) NULL,
    manual_potential_risk_level VARCHAR(16) NULL,
    review_decision VARCHAR(16) NOT NULL,
    review_comment TEXT NULL,
    reviewer VARCHAR(128) NOT NULL,
    reviewed_at DATETIME(3) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_manual_review_public_id (public_id),
    KEY idx_event_manual_review_latest (event_id, reviewed_at DESC, id DESC),
    CONSTRAINT chk_event_manual_review_decision CHECK (review_decision IN ('CONFIRMED','MODIFIED','RETURNED')),
    CONSTRAINT chk_event_manual_review_current_risk CHECK (manual_current_risk_level IS NULL OR manual_current_risk_level IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    CONSTRAINT chk_event_manual_review_potential_risk CHECK (manual_potential_risk_level IS NULL OR manual_potential_risk_level IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    CONSTRAINT fk_event_manual_review_event FOREIGN KEY (event_id) REFERENCES public_opinion_event (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE routing_record (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    event_id BIGINT NOT NULL,
    issue_code VARCHAR(64) NULL,
    recommended_primary_department VARCHAR(64) NULL,
    recommended_assist_departments_json JSON NOT NULL,
    final_primary_department VARCHAR(64) NULL,
    final_assist_departments_json JSON NOT NULL,
    route_reasons_json JSON NOT NULL,
    manual_confirmed TINYINT(1) NOT NULL DEFAULT 0,
    operator VARCHAR(128) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_routing_record_public_id (public_id),
    KEY idx_routing_record_latest (event_id, created_at DESC, id DESC),
    CONSTRAINT chk_routing_record_manual_confirmed CHECK (manual_confirmed IN (0,1)),
    CONSTRAINT fk_routing_record_event FOREIGN KEY (event_id) REFERENCES public_opinion_event (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE work_order (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    event_id BIGINT NOT NULL,
    routing_record_id BIGINT NULL,
    title VARCHAR(512) NOT NULL,
    primary_department VARCHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL,
    priority VARCHAR(16) NOT NULL,
    assignee VARCHAR(128) NULL,
    handling_requirement TEXT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    accepted_at DATETIME(3) NULL,
    completed_at DATETIME(3) NULL,
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_work_order_public_id (public_id),
    KEY idx_work_order_event_created (event_id, created_at DESC, id DESC),
    CONSTRAINT chk_work_order_status CHECK (status IN ('CREATED','ACCEPTED','PROCESSING','COMPLETED','REJECTED')),
    CONSTRAINT chk_work_order_priority CHECK (priority IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    CONSTRAINT fk_work_order_event FOREIGN KEY (event_id) REFERENCES public_opinion_event (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_work_order_routing FOREIGN KEY (routing_record_id) REFERENCES routing_record (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE handling_feedback (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    work_order_id BIGINT NOT NULL,
    handling_result TEXT NULL,
    action_taken TEXT NULL,
    customer_contact_result VARCHAR(512) NULL,
    public_response_status VARCHAR(64) NULL,
    feedback_operator VARCHAR(128) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_handling_feedback_public_id (public_id),
    KEY idx_handling_feedback_work_order (work_order_id, created_at DESC, id DESC),
    CONSTRAINT fk_handling_feedback_work_order FOREIGN KEY (work_order_id) REFERENCES work_order (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE observation_record (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    event_id BIGINT NOT NULL,
    observation_status VARCHAR(32) NOT NULL,
    observation_comment TEXT NULL,
    current_risk_level VARCHAR(16) NULL,
    potential_risk_level VARCHAR(16) NULL,
    decision VARCHAR(32) NOT NULL,
    operator VARCHAR(128) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_observation_record_public_id (public_id),
    KEY idx_observation_record_event (event_id, created_at DESC, id DESC),
    CONSTRAINT chk_observation_record_decision CHECK (decision IN ('CONTINUE_OBSERVING','CLOSE','REOPEN')),
    CONSTRAINT fk_observation_record_event FOREIGN KEY (event_id) REFERENCES public_opinion_event (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE event_operation_log (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    event_id BIGINT NOT NULL,
    operation_type VARCHAR(64) NOT NULL,
    operation_summary VARCHAR(1024) NOT NULL,
    operator VARCHAR(128) NOT NULL,
    related_public_id VARCHAR(64) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_operation_log_public_id (public_id),
    KEY idx_event_operation_log_timeline (event_id, created_at DESC, id DESC),
    CONSTRAINT fk_event_operation_log_event FOREIGN KEY (event_id) REFERENCES public_opinion_event (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- The following configuration is deliberately DEMO_BASELINE data supplied for the
-- fast-track UI. It is not a bank production routing policy.
CREATE TABLE demo_department (
    id BIGINT NOT NULL,
    department_code VARCHAR(64) NOT NULL,
    department_name VARCHAR(128) NOT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    source VARCHAR(32) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_demo_department_code (department_code),
    CONSTRAINT chk_demo_department_enabled CHECK (enabled IN (0,1)),
    CONSTRAINT chk_demo_department_source CHECK (source = 'DEMO_BASELINE')
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE demo_issue_route_mapping (
    id BIGINT NOT NULL,
    issue_code VARCHAR(64) NOT NULL,
    primary_department_code VARCHAR(64) NOT NULL,
    assist_departments_json JSON NOT NULL,
    source VARCHAR(32) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_demo_issue_route_mapping_issue (issue_code),
    CONSTRAINT chk_demo_issue_route_mapping_source CHECK (source = 'DEMO_BASELINE'),
    CONSTRAINT fk_demo_issue_route_primary_department FOREIGN KEY (primary_department_code) REFERENCES demo_department (department_code) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE demo_event_workflow_default (
    id BIGINT NOT NULL,
    event_code VARCHAR(128) NOT NULL,
    issue_code VARCHAR(64) NOT NULL,
    default_work_order_title VARCHAR(512) NOT NULL,
    default_handling_requirement TEXT NOT NULL,
    source VARCHAR(32) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_demo_event_workflow_default_event (event_code),
    CONSTRAINT chk_demo_event_workflow_default_source CHECK (source = 'DEMO_BASELINE'),
    CONSTRAINT fk_demo_event_workflow_default_event FOREIGN KEY (event_code) REFERENCES public_opinion_event (event_code) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO demo_department (id, department_code, department_name, enabled, source) VALUES
 (75090000000000001,'TRADING_ASSET_RISK','交易及资产风险管理部',1,'DEMO_BASELINE'),
 (75090000000000002,'CREDIT_RISK','信用风险管理部',1,'DEMO_BASELINE'),
 (75090000000000003,'CUSTOMER_SERVICE','客户服务部',1,'DEMO_BASELINE'),
 (75090000000000004,'OPERATIONS','运营管理部',1,'DEMO_BASELINE'),
 (75090000000000005,'DIVERSIFIED_MARKETING','多元营销中心',1,'DEMO_BASELINE'),
 (75090000000000006,'MARKETING_PROMOTION','行销推广部',1,'DEMO_BASELINE'),
 (75090000000000007,'CUSTOMER_OPERATIONS','客户经营部',1,'DEMO_BASELINE'),
 (75090000000000008,'MARKET_PLANNING','市场企划部',1,'DEMO_BASELINE'),
 (75090000000000009,'OPINION_PR','舆情与公关协同组',1,'DEMO_BASELINE');

INSERT INTO demo_issue_route_mapping (id, issue_code, primary_department_code, assist_departments_json, source) VALUES
 (75090000000000101,'REPAYMENT_POLICY_DISPUTE','TRADING_ASSET_RISK',JSON_ARRAY('OPERATIONS'),'DEMO_BASELINE'),
 (75090000000000102,'REPAYMENT_CHANNEL_FAILURE','OPERATIONS',JSON_ARRAY('TRADING_ASSET_RISK'),'DEMO_BASELINE'),
 (75090000000000103,'COLLECTION_METHOD','TRADING_ASSET_RISK',JSON_ARRAY(),'DEMO_BASELINE'),
 (75090000000000104,'INTEREST_FEE','TRADING_ASSET_RISK',JSON_ARRAY(),'DEMO_BASELINE'),
 (75090000000000105,'CREDIT_REPORT_DISPUTE','CREDIT_RISK',JSON_ARRAY(),'DEMO_BASELINE'),
 (75090000000000106,'DATA_LEAK','CUSTOMER_SERVICE',JSON_ARRAY('OPERATIONS'),'DEMO_BASELINE'),
 (75090000000000107,'ACCOUNT_SECURITY','OPERATIONS',JSON_ARRAY('CUSTOMER_SERVICE'),'DEMO_BASELINE'),
 (75090000000000108,'TELEMARKETING','DIVERSIFIED_MARKETING',JSON_ARRAY(),'DEMO_BASELINE'),
 (75090000000000109,'CARD_MARKETING','MARKETING_PROMOTION',JSON_ARRAY(),'DEMO_BASELINE'),
 (75090000000000110,'INSTALLMENT_PRODUCT','CUSTOMER_OPERATIONS',JSON_ARRAY(),'DEMO_BASELINE'),
 (75090000000000111,'MOBILE_APP','MARKET_PLANNING',JSON_ARRAY(),'DEMO_BASELINE');

INSERT INTO demo_event_workflow_default (id, event_code, issue_code, default_work_order_title, default_handling_requirement, source)
VALUES (75090000000000201, 'EVT-0215NY607ZWV6', 'REPAYMENT_POLICY_DISPUTE', '【Demo】核查还款规则争议并给出处置反馈', '请核查还款规则告知、渠道说明与客户沟通记录；在 Demo 中填写处理措施和反馈。', 'DEMO_BASELINE');
