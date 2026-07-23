-- M3-A reruns replace the current materialized events while retaining historical run details.
-- The old event database id is intentionally nulled; detail rows still retain run/content/status/basis.
ALTER TABLE event_aggregation_detail
    DROP FOREIGN KEY fk_event_aggregation_detail_event,
    ADD CONSTRAINT fk_event_aggregation_detail_event_on_replace
        FOREIGN KEY (event_id) REFERENCES public_opinion_event (id)
        ON DELETE SET NULL ON UPDATE RESTRICT;
