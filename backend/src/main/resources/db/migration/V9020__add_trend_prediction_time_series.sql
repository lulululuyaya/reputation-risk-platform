-- Trend prediction and time-series MVP. This migration is additive: existing
-- snapshots, events, risk assessments and source content are never rewritten.
ALTER TABLE metric_snapshot
    ADD COLUMN hot_rank INT UNSIGNED NULL AFTER view_count,
    ADD COLUMN data_source VARCHAR(64) NOT NULL DEFAULT 'LEGACY_IMPORT' AFTER hot_rank;

CREATE TABLE event_metric_hourly (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    event_id BIGINT NOT NULL,
    bucket_time DATETIME(3) NOT NULL,
    content_count INT UNSIGNED NOT NULL DEFAULT 0,
    new_content_count INT UNSIGNED NOT NULL DEFAULT 0,
    platform_count INT UNSIGNED NOT NULL DEFAULT 0,
    like_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    comment_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    share_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    view_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    negative_content_count INT UNSIGNED NOT NULL DEFAULT 0,
    negative_ratio DECIMAL(6,5) NOT NULL DEFAULT 0,
    media_count INT UNSIGNED NOT NULL DEFAULT 0,
    kol_count INT UNSIGNED NOT NULL DEFAULT 0,
    cross_platform_flag TINYINT(1) NOT NULL DEFAULT 0,
    data_completeness DECIMAL(6,5) NOT NULL DEFAULT 0,
    is_simulated TINYINT(1) NOT NULL DEFAULT 0,
    data_version VARCHAR(64) NOT NULL DEFAULT 'LIVE',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_metric_hourly_public_id (public_id),
    UNIQUE KEY uk_event_metric_hourly_event_bucket (event_id, bucket_time),
    KEY idx_event_metric_hourly_bucket (bucket_time),
    CONSTRAINT chk_event_metric_hourly_ratios CHECK (
        negative_ratio BETWEEN 0 AND 1 AND data_completeness BETWEEN 0 AND 1
    ),
    CONSTRAINT fk_event_metric_hourly_event FOREIGN KEY (event_id)
        REFERENCES public_opinion_event (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE event_prediction_record (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    event_id BIGINT NOT NULL,
    prediction_time DATETIME(3) NOT NULL,
    prediction_window_hours INT UNSIGNED NOT NULL,
    trend_direction VARCHAR(32) NOT NULL,
    escalation_probability DECIMAL(7,6) NULL,
    prediction_confidence DECIMAL(7,6) NOT NULL,
    current_heat_score DECIMAL(14,4) NOT NULL DEFAULT 0,
    growth_score DECIMAL(10,6) NOT NULL DEFAULT 0,
    cross_platform_score DECIMAL(10,6) NOT NULL DEFAULT 0,
    media_kol_score DECIMAL(10,6) NOT NULL DEFAULT 0,
    negative_growth_score DECIMAL(10,6) NOT NULL DEFAULT 0,
    sensitive_risk_score DECIMAL(10,6) NOT NULL DEFAULT 0,
    feature_snapshot_json JSON NOT NULL,
    predicted_reasons_json JSON NOT NULL,
    data_start_time DATETIME(3) NULL,
    data_end_time DATETIME(3) NULL,
    snapshot_count INT UNSIGNED NOT NULL DEFAULT 0,
    data_completeness DECIMAL(7,6) NOT NULL DEFAULT 0,
    insufficient_data_reason VARCHAR(512) NULL,
    rule_version VARCHAR(64) NOT NULL,
    model_version VARCHAR(64) NOT NULL,
    is_simulated TINYINT(1) NOT NULL DEFAULT 0,
    data_version VARCHAR(64) NOT NULL DEFAULT 'LIVE',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_prediction_public_id (public_id),
    KEY idx_event_prediction_event_time (event_id, prediction_time),
    KEY idx_event_prediction_event_data_end (event_id, data_end_time),
    CONSTRAINT chk_event_prediction_direction CHECK (trend_direction IN (
        'DECREASING','STABLE','SLOW_RISING','RAPID_RISING','REBOUNDING','INSUFFICIENT_DATA'
    )),
    CONSTRAINT chk_event_prediction_probability CHECK (
        (escalation_probability IS NULL OR escalation_probability BETWEEN 0 AND 1)
        AND prediction_confidence BETWEEN 0 AND 1
        AND data_completeness BETWEEN 0 AND 1
    ),
    CONSTRAINT fk_event_prediction_event FOREIGN KEY (event_id)
        REFERENCES public_opinion_event (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
