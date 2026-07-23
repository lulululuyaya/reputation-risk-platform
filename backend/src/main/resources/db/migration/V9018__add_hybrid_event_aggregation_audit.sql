-- M3-B: hybrid semantic event aggregation support.
-- These tables are append/cache/audit only; they do not change current event or work-order state machines.

CREATE TABLE event_content_embedding (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    content_id BIGINT NOT NULL,
    embedding_model VARCHAR(128) NOT NULL,
    embedding_version VARCHAR(128) NULL,
    text_fingerprint CHAR(64) NOT NULL,
    vector_dimension INT UNSIGNED NOT NULL,
    vector_json JSON NOT NULL,
    generated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    is_simulated TINYINT(1) NOT NULL DEFAULT 0,
    data_version VARCHAR(64) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_content_embedding_public_id (public_id),
    UNIQUE KEY uk_event_content_embedding_content_model_text (content_id, embedding_model, text_fingerprint),
    KEY idx_event_content_embedding_model (embedding_model, generated_at),
    CONSTRAINT fk_event_content_embedding_content FOREIGN KEY (content_id)
        REFERENCES raw_public_opinion (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE event_semantic_match_audit (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    run_id BIGINT NULL,
    aggregation_key VARCHAR(64) NOT NULL,
    candidate_content_id BIGINT NOT NULL,
    matched_content_id BIGINT NULL,
    event_id BIGINT NULL,
    decision_stage VARCHAR(32) NOT NULL,
    decision_code VARCHAR(64) NOT NULL,
    final_score DECIMAL(6,5) NOT NULL,
    feature_json JSON NOT NULL,
    recall_reasons_json JSON NOT NULL,
    embedding_enabled TINYINT(1) NOT NULL DEFAULT 0,
    embedding_model VARCHAR(128) NULL,
    embedding_similarity DECIMAL(7,6) NULL,
    llm_review_used TINYINT(1) NOT NULL DEFAULT 0,
    llm_same_event TINYINT(1) NULL,
    llm_confidence DECIMAL(7,6) NULL,
    llm_model_name VARCHAR(128) NULL,
    llm_model_version VARCHAR(128) NULL,
    llm_prompt_version VARCHAR(128) NULL,
    llm_duration_ms INT UNSIGNED NULL,
    degradation_reason VARCHAR(512) NULL,
    is_simulated TINYINT(1) NOT NULL DEFAULT 0,
    data_version VARCHAR(64) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_semantic_match_audit_public_id (public_id),
    KEY idx_event_semantic_match_run_candidate (run_id, candidate_content_id),
    KEY idx_event_semantic_match_aggregation_key (aggregation_key, decision_stage),
    CONSTRAINT fk_event_semantic_match_run FOREIGN KEY (run_id)
        REFERENCES event_aggregation_run (id) ON DELETE SET NULL ON UPDATE RESTRICT,
    CONSTRAINT fk_event_semantic_match_candidate FOREIGN KEY (candidate_content_id)
        REFERENCES raw_public_opinion (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_event_semantic_match_matched FOREIGN KEY (matched_content_id)
        REFERENCES raw_public_opinion (id) ON DELETE SET NULL ON UPDATE RESTRICT,
    CONSTRAINT fk_event_semantic_match_event FOREIGN KEY (event_id)
        REFERENCES public_opinion_event (id) ON DELETE SET NULL ON UPDATE RESTRICT,
    CONSTRAINT chk_event_semantic_match_stage CHECK (decision_stage IN ('AUTO_MERGE', 'AUTO_SEPARATE', 'GRAY_ZONE', 'LLM_CONFIRMED', 'LLM_REJECTED', 'DEGRADED_RULE_ONLY')),
    CONSTRAINT chk_event_semantic_match_code CHECK (decision_code IN ('MERGED', 'SEPARATED', 'MANUAL_REVIEW', 'DEGRADED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE event_aggregation_evaluation_run (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    evaluation_key VARCHAR(64) NOT NULL,
    aggregation_key VARCHAR(64) NOT NULL,
    ground_truth_version VARCHAR(64) NOT NULL,
    dataset_version VARCHAR(64) NOT NULL,
    strategy_code VARCHAR(64) NOT NULL,
    input_count INT UNSIGNED NOT NULL DEFAULT 0,
    pairwise_precision DECIMAL(7,6) NULL,
    pairwise_recall DECIMAL(7,6) NULL,
    pairwise_f1 DECIMAL(7,6) NULL,
    false_merge_count INT UNSIGNED NOT NULL DEFAULT 0,
    missed_merge_count INT UNSIGNED NOT NULL DEFAULT 0,
    singleton_event_ratio DECIMAL(7,6) NULL,
    llm_call_count INT UNSIGNED NOT NULL DEFAULT 0,
    average_latency_ms INT UNSIGNED NULL,
    degradation_count INT UNSIGNED NOT NULL DEFAULT 0,
    metrics_json JSON NOT NULL,
    report_path VARCHAR(512) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_aggregation_eval_public_id (public_id),
    KEY idx_event_aggregation_eval_key (evaluation_key, aggregation_key, strategy_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
