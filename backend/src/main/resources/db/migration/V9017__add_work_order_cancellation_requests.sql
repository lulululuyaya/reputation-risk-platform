-- Demo work-order cancellation governance.
-- A cancellation request is append-only audit evidence. Confirming a request
-- may mark the work order CANCELLED, but never closes the parent event.

ALTER TABLE work_order
    DROP CHECK chk_work_order_status;

ALTER TABLE work_order
    ADD CONSTRAINT chk_work_order_status
        CHECK (status IN ('CREATED','ACCEPTED','PROCESSING','COMPLETED','REJECTED','CANCELLED'));

CREATE TABLE work_order_cancellation_request (
    id BIGINT NOT NULL,
    public_id VARCHAR(64) NOT NULL,
    work_order_id BIGINT NOT NULL,
    event_id BIGINT NOT NULL,
    reason_code VARCHAR(32) NOT NULL,
    reason_detail TEXT NULL,
    request_status VARCHAR(16) NOT NULL,
    requester VARCHAR(128) NOT NULL,
    requested_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    decision_operator VARCHAR(128) NULL,
    decision_comment TEXT NULL,
    decided_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_work_order_cancel_public_id (public_id),
    KEY idx_work_order_cancel_work_latest (work_order_id, requested_at DESC, id DESC),
    KEY idx_work_order_cancel_event_latest (event_id, requested_at DESC, id DESC),
    CONSTRAINT chk_work_order_cancel_reason CHECK (reason_code IN ('DUPLICATE','CREATED_BY_MISTAKE','EVENT_MERGED','FALSE_POSITIVE','ROUTING_ERROR')),
    CONSTRAINT chk_work_order_cancel_status CHECK (request_status IN ('PENDING','APPROVED','REJECTED')),
    CONSTRAINT fk_work_order_cancel_work FOREIGN KEY (work_order_id) REFERENCES work_order (id) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_work_order_cancel_event FOREIGN KEY (event_id) REFERENCES public_opinion_event (id) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
