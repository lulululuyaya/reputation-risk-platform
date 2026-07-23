CREATE TABLE source_platform (
    id BIGINT NOT NULL AUTO_INCREMENT,
    platform_code VARCHAR(64) NOT NULL,
    platform_name VARCHAR(128) NOT NULL,
    platform_nature_code VARCHAR(64) NOT NULL,
    enabled TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_source_platform_code (platform_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE publisher_account (
    id BIGINT NOT NULL AUTO_INCREMENT,
    platform_id BIGINT NOT NULL,
    source_account_id VARCHAR(128) NOT NULL,
    display_name VARCHAR(256) NOT NULL,
    publisher_type_code VARCHAR(64) NOT NULL,
    verified TINYINT(1) NOT NULL DEFAULT 0,
    follower_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    profile_url VARCHAR(1024) NULL,
    is_simulated TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_publisher_account_platform_source (platform_id, source_account_id),
    KEY idx_publisher_account_platform (platform_id),
    CONSTRAINT fk_publisher_account_platform
        FOREIGN KEY (platform_id) REFERENCES source_platform (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE raw_public_opinion (
    id BIGINT NOT NULL AUTO_INCREMENT,
    platform_id BIGINT NOT NULL,
    publisher_id BIGINT NULL,
    source_content_id VARCHAR(128) NOT NULL,
    content_type_code VARCHAR(64) NOT NULL,
    title VARCHAR(512) NULL,
    content_text LONGTEXT NOT NULL,
    cleaned_text LONGTEXT NULL,
    source_url VARCHAR(2048) NULL,
    media_type_code VARCHAR(64) NOT NULL,
    media_resources JSON NULL,
    published_at DATETIME(3) NOT NULL,
    collected_at DATETIME(3) NULL,
    imported_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    raw_payload JSON NULL,
    is_simulated TINYINT(1) NOT NULL DEFAULT 0,
    data_version VARCHAR(32) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_raw_opinion_platform_source (platform_id, source_content_id),
    KEY idx_raw_opinion_platform_published (platform_id, published_at),
    KEY idx_raw_opinion_publisher_published (publisher_id, published_at),
    KEY idx_raw_opinion_content_type (content_type_code),
    CONSTRAINT fk_raw_opinion_platform
        FOREIGN KEY (platform_id) REFERENCES source_platform (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_raw_opinion_publisher
        FOREIGN KEY (publisher_id) REFERENCES publisher_account (id)
        ON DELETE SET NULL ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE public_opinion_comment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    platform_id BIGINT NOT NULL,
    content_id BIGINT NOT NULL,
    publisher_id BIGINT NULL,
    source_comment_id VARCHAR(128) NOT NULL,
    parent_comment_id BIGINT NULL,
    root_comment_id BIGINT NULL,
    comment_level TINYINT UNSIGNED NOT NULL,
    comment_text LONGTEXT NOT NULL,
    published_at DATETIME(3) NOT NULL,
    collected_at DATETIME(3) NULL,
    is_simulated TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_opinion_comment_platform_source (platform_id, source_comment_id),
    KEY idx_opinion_comment_content_published (content_id, published_at),
    KEY idx_opinion_comment_parent (parent_comment_id),
    KEY idx_opinion_comment_root (root_comment_id),
    CONSTRAINT chk_opinion_comment_level CHECK (comment_level IN (1, 2)),
    CONSTRAINT chk_opinion_comment_hierarchy CHECK (
        (comment_level = 1 AND parent_comment_id IS NULL AND root_comment_id IS NULL)
        OR (comment_level = 2 AND parent_comment_id IS NOT NULL AND root_comment_id IS NOT NULL)
    ),
    CONSTRAINT fk_opinion_comment_platform
        FOREIGN KEY (platform_id) REFERENCES source_platform (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_opinion_comment_content
        FOREIGN KEY (content_id) REFERENCES raw_public_opinion (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_opinion_comment_publisher
        FOREIGN KEY (publisher_id) REFERENCES publisher_account (id)
        ON DELETE SET NULL ON UPDATE RESTRICT,
    CONSTRAINT fk_opinion_comment_parent
        FOREIGN KEY (parent_comment_id) REFERENCES public_opinion_comment (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_opinion_comment_root
        FOREIGN KEY (root_comment_id) REFERENCES public_opinion_comment (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE metric_snapshot (
    id BIGINT NOT NULL AUTO_INCREMENT,
    content_id BIGINT NOT NULL,
    snapshot_at DATETIME(3) NOT NULL,
    like_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    favorite_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    comment_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    repost_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    share_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    view_count BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_metric_snapshot_content_time (content_id, snapshot_at),
    KEY idx_metric_snapshot_snapshot_at (snapshot_at),
    CONSTRAINT fk_metric_snapshot_content
        FOREIGN KEY (content_id) REFERENCES raw_public_opinion (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE public_opinion_event (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_code VARCHAR(128) NOT NULL,
    event_title VARCHAR(512) NOT NULL,
    event_summary TEXT NULL,
    business_topic_code VARCHAR(64) NOT NULL,
    issue_code VARCHAR(64) NULL,
    current_risk_level VARCHAR(32) NOT NULL,
    potential_risk_level VARCHAR(32) NOT NULL,
    priority_code VARCHAR(32) NOT NULL,
    status_code VARCHAR(32) NOT NULL,
    event_start_at DATETIME(3) NOT NULL,
    event_end_at DATETIME(3) NULL,
    version INT UNSIGNED NOT NULL DEFAULT 0,
    is_simulated TINYINT(1) NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_public_opinion_event_code (event_code),
    KEY idx_public_opinion_event_status_risk (status_code, current_risk_level),
    KEY idx_public_opinion_event_start_at (event_start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE event_content_relation (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_id BIGINT NOT NULL,
    content_id BIGINT NOT NULL,
    relation_type_code VARCHAR(64) NOT NULL,
    is_primary TINYINT(1) NOT NULL DEFAULT 0,
    relation_confidence DECIMAL(5, 4) NOT NULL,
    related_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_content_relation (event_id, content_id, relation_type_code),
    KEY idx_event_content_relation_content (content_id),
    CONSTRAINT chk_event_content_relation_confidence CHECK (relation_confidence >= 0 AND relation_confidence <= 1),
    CONSTRAINT fk_event_content_relation_event
        FOREIGN KEY (event_id) REFERENCES public_opinion_event (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_event_content_relation_content
        FOREIGN KEY (content_id) REFERENCES raw_public_opinion (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE content_analysis (
    id BIGINT NOT NULL AUTO_INCREMENT,
    content_id BIGINT NOT NULL,
    analysis_version INT UNSIGNED NOT NULL,
    relevance_code VARCHAR(32) NOT NULL,
    content_category_code VARCHAR(64) NOT NULL,
    sentiment_code VARCHAR(32) NOT NULL,
    business_topic_code VARCHAR(64) NOT NULL,
    risk_level_code VARCHAR(32) NOT NULL,
    risk_type_code VARCHAR(64) NULL,
    is_complaint TINYINT(1) NOT NULL DEFAULT 0,
    involves_regulation TINYINT(1) NOT NULL DEFAULT 0,
    is_media_report TINYINT(1) NOT NULL DEFAULT 0,
    is_official_response TINYINT(1) NOT NULL DEFAULT 0,
    need_manual_review TINYINT(1) NOT NULL DEFAULT 0,
    manual_review_reason VARCHAR(1024) NULL,
    confidence DECIMAL(5, 4) NOT NULL,
    analysis_source_code VARCHAR(32) NOT NULL,
    model_name VARCHAR(128) NULL,
    prompt_version VARCHAR(64) NULL,
    label_version VARCHAR(64) NULL,
    result_json JSON NULL,
    analyzed_at DATETIME(3) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_content_analysis_content_version (content_id, analysis_version),
    KEY idx_content_analysis_review_risk (need_manual_review, risk_level_code),
    CONSTRAINT chk_content_analysis_confidence CHECK (confidence >= 0 AND confidence <= 1),
    CONSTRAINT fk_content_analysis_content
        FOREIGN KEY (content_id) REFERENCES raw_public_opinion (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
