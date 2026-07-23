-- Work-order assignment notifications only. No dueAt/SLA/timeout scheduler is introduced.
CREATE TABLE IF NOT EXISTS notification_message (
    id BIGINT NOT NULL,
    notification_code VARCHAR(64) NOT NULL,
    notification_type VARCHAR(64) NOT NULL,
    severity VARCHAR(16) NOT NULL,
    title VARCHAR(256) NOT NULL,
    content VARCHAR(1024) NOT NULL,
    business_type VARCHAR(64) NOT NULL,
    business_code VARCHAR(64) NOT NULL,
    target_route VARCHAR(256) NOT NULL,
    source_action VARCHAR(64) NOT NULL,
    dedup_key VARCHAR(256) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_notification_message_code (notification_code),
    UNIQUE KEY uk_notification_message_dedup (dedup_key),
    KEY idx_notification_message_business (business_type, business_code, created_at DESC),
    CONSTRAINT chk_notification_message_type CHECK (notification_type IN ('WORK_ORDER_ASSIGNED','WORK_ORDER_REASSIGNED')),
    CONSTRAINT chk_notification_message_severity CHECK (severity IN ('INFO','WARNING','CRITICAL'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS notification_recipient (
    id BIGINT NOT NULL,
    notification_id BIGINT NOT NULL,
    recipient_user_id VARCHAR(64) NOT NULL,
    read_status VARCHAR(16) NOT NULL DEFAULT 'UNREAD',
    read_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_notification_recipient_pair (notification_id, recipient_user_id),
    KEY idx_notification_recipient_user_read (recipient_user_id, read_status, created_at DESC),
    CONSTRAINT chk_notification_recipient_status CHECK (read_status IN ('UNREAD','READ')),
    CONSTRAINT fk_notification_recipient_message FOREIGN KEY (notification_id) REFERENCES notification_message (id) ON DELETE CASCADE ON UPDATE RESTRICT,
    CONSTRAINT fk_notification_recipient_user FOREIGN KEY (recipient_user_id) REFERENCES local_user_account (user_id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
