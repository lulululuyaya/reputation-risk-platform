-- One candidate per source event/work-order/type. 0 represents an event-level candidate (no work order).
ALTER TABLE knowledge_candidate
    ADD COLUMN source_work_order_key BIGINT AS (COALESCE(work_order_id, 0)) STORED,
    ADD UNIQUE KEY uk_knowledge_candidate_source_type (event_id, source_work_order_key, candidate_type);
