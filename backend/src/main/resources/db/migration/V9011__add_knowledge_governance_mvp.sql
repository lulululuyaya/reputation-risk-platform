-- M6.5 knowledge governance MVP. All published knowledge is versioned and
-- candidates remain review-only until an explicit publish action.
ALTER TABLE knowledge_candidate
    ADD COLUMN risk_types_json JSON NULL AFTER issue_code,
    ADD COLUMN generation_mode VARCHAR(32) NULL AFTER knowledge_value_reasons_json,
    ADD COLUMN version INT NOT NULL DEFAULT 1 AFTER status,
    ADD COLUMN updated_by VARCHAR(128) NULL AFTER created_by;

ALTER TABLE knowledge_candidate DROP CHECK chk_knowledge_candidate_status;
ALTER TABLE knowledge_candidate
    ADD CONSTRAINT chk_knowledge_candidate_status CHECK (status IN ('DRAFT','GENERATED','REVIEW_PENDING','APPROVED','REJECTED','PUBLISHED','ARCHIVED'));

UPDATE knowledge_candidate
SET generation_mode = COALESCE(generation_mode, 'FALLBACK_TEMPLATE'),
    risk_types_json = COALESCE(risk_types_json, JSON_ARRAY()),
    updated_by = COALESCE(updated_by, created_by);

CREATE TABLE case_record (
    id BIGINT NOT NULL, public_id VARCHAR(64) NOT NULL, current_version_id BIGINT NULL, source_candidate_id BIGINT NOT NULL, source_event_id BIGINT NULL,
    case_title VARCHAR(512) NOT NULL, business_category_code VARCHAR(64) NULL, issue_code VARCHAR(64) NULL,
    highest_current_risk_level VARCHAR(16) NULL, highest_potential_risk_level VARCHAR(16) NULL, primary_department_code VARCHAR(64) NULL,
    status VARCHAR(16) NOT NULL, confidentiality_level VARCHAR(32) NOT NULL DEFAULT 'DEMO_INTERNAL', published_at DATETIME(3) NULL, published_by VARCHAR(128) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3), updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id), UNIQUE KEY uk_case_public_id (public_id), UNIQUE KEY uk_case_source_candidate (source_candidate_id), KEY idx_case_search (status, issue_code, business_category_code, primary_department_code, published_at DESC),
    CONSTRAINT chk_case_status CHECK (status IN ('DRAFT','PUBLISHED','ARCHIVED')),
    CONSTRAINT fk_case_candidate FOREIGN KEY (source_candidate_id) REFERENCES knowledge_candidate(id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_case_event FOREIGN KEY (source_event_id) REFERENCES public_opinion_event (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE case_version (
    id BIGINT NOT NULL, public_id VARCHAR(64) NOT NULL, case_id BIGINT NOT NULL, version_number INT NOT NULL, case_title VARCHAR(512) NOT NULL,
    event_background TEXT NULL, core_issue TEXT NULL, propagation_process TEXT NULL, risk_evolution JSON NULL, handling_objective TEXT NULL, handling_actions TEXT NULL,
    handling_timeline_json JSON NULL, final_result TEXT NULL, handling_effect TEXT NULL, effective_experience TEXT NULL, problems_and_lessons TEXT NULL,
    applicable_scenarios JSON NULL, recurrence_status VARCHAR(64) NULL, tags_json JSON NULL, source_snapshot_json JSON NOT NULL,
    change_summary VARCHAR(1024) NOT NULL, created_by VARCHAR(128) NOT NULL, created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id), UNIQUE KEY uk_case_version_public_id (public_id), UNIQUE KEY uk_case_version_number (case_id, version_number),
    CONSTRAINT fk_case_version_case FOREIGN KEY (case_id) REFERENCES case_record(id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sop (
    id BIGINT NOT NULL, public_id VARCHAR(64) NOT NULL, sop_code VARCHAR(64) NOT NULL, sop_name VARCHAR(512) NOT NULL,
    business_category_code VARCHAR(64) NULL, issue_code VARCHAR(64) NULL, primary_department_code VARCHAR(64) NULL, current_version_id BIGINT NULL,
    status VARCHAR(16) NOT NULL, created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3), updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id), UNIQUE KEY uk_sop_public_id (public_id), UNIQUE KEY uk_sop_code (sop_code), KEY idx_sop_search (status, issue_code, business_category_code, primary_department_code),
    CONSTRAINT chk_sop_status CHECK (status IN ('DRAFT','PUBLISHED','EXPIRED','ARCHIVED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sop_version (
    id BIGINT NOT NULL, public_id VARCHAR(64) NOT NULL, sop_id BIGINT NOT NULL, version_number INT NOT NULL, version_label VARCHAR(32) NOT NULL,
    applicable_risk_levels_json JSON NULL, applicable_risk_types_json JSON NULL, trigger_conditions TEXT NULL, exclusion_conditions TEXT NULL, assist_departments_json JSON NULL,
    effective_from DATETIME(3) NULL, effective_to DATETIME(3) NULL, status VARCHAR(16) NOT NULL, source_case_ids_json JSON NULL, change_summary VARCHAR(1024) NOT NULL,
    approved_by VARCHAR(128) NULL, approved_at DATETIME(3) NULL, published_by VARCHAR(128) NULL, published_at DATETIME(3) NULL, created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id), UNIQUE KEY uk_sop_version_public_id (public_id), UNIQUE KEY uk_sop_version_number (sop_id, version_number), KEY idx_sop_version_effective (status, effective_from, effective_to),
    CONSTRAINT chk_sop_version_status CHECK (status IN ('DRAFT','IN_REVIEW','PUBLISHED','EXPIRED','REJECTED')),
    CONSTRAINT fk_sop_version_sop FOREIGN KEY (sop_id) REFERENCES sop(id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sop_step (
    id BIGINT NOT NULL, public_id VARCHAR(64) NOT NULL, sop_version_id BIGINT NOT NULL, step_order INT NOT NULL, step_name VARCHAR(512) NOT NULL,
    executor_department_code VARCHAR(64) NULL, executor_role VARCHAR(128) NULL, operation_instruction TEXT NULL, deadline_minutes INT NULL, prerequisite TEXT NULL,
    required_evidence_json JSON NULL, expected_output TEXT NULL, approval_required TINYINT(1) NOT NULL DEFAULT 0, approval_role VARCHAR(128) NULL,
    failure_handling TEXT NULL, source_reference VARCHAR(512) NULL, created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id), UNIQUE KEY uk_sop_step_public_id (public_id), UNIQUE KEY uk_sop_step_order (sop_version_id, step_order),
    CONSTRAINT fk_sop_step_version FOREIGN KEY (sop_version_id) REFERENCES sop_version(id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE knowledge_review_record (
    id BIGINT NOT NULL, public_id VARCHAR(64) NOT NULL, candidate_id BIGINT NOT NULL, review_action VARCHAR(32) NOT NULL, review_comment TEXT NULL, reviewer VARCHAR(128) NOT NULL,
    before_status VARCHAR(16) NOT NULL, after_status VARCHAR(16) NOT NULL, created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id), UNIQUE KEY uk_knowledge_review_public_id (public_id), KEY idx_knowledge_review_candidate (candidate_id, created_at DESC, id DESC),
    CONSTRAINT chk_knowledge_review_action CHECK (review_action IN ('SUBMIT','APPROVE','REJECT','RETURN_FOR_EDIT','PUBLISH','ARCHIVE')),
    CONSTRAINT fk_knowledge_review_candidate FOREIGN KEY (candidate_id) REFERENCES knowledge_candidate(id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE knowledge_source_relation (
    id BIGINT NOT NULL, public_id VARCHAR(64) NOT NULL, knowledge_type VARCHAR(16) NOT NULL, knowledge_public_id VARCHAR(64) NOT NULL,
    source_type VARCHAR(32) NOT NULL, source_public_id VARCHAR(64) NOT NULL, relation_type VARCHAR(32) NOT NULL, source_summary TEXT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id), UNIQUE KEY uk_knowledge_source_public_id (public_id), UNIQUE KEY uk_knowledge_source_relation (knowledge_type, knowledge_public_id, source_type, source_public_id, relation_type), KEY idx_knowledge_source_lookup (knowledge_type, knowledge_public_id),
    CONSTRAINT chk_knowledge_source_kind CHECK (knowledge_type IN ('CANDIDATE','CASE','SOP')),
    CONSTRAINT chk_knowledge_source_relation CHECK (relation_type IN ('GENERATED_FROM','SUPPORTED_BY','DERIVED_FROM','REFERENCES','SUPERSEDES'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
