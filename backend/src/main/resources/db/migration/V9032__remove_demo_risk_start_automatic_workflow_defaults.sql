-- The EVT-000SMX3R5ZM01 walkthrough is recorded as a manual workflow.
-- Remove only the event-specific automatic defaults introduced for this demo;
-- the event, its source data, and the general department routing catalog remain.
DELETE FROM demo_event_workflow_default
WHERE event_code = 'EVT-000SMX3R5ZM01'
  AND source = 'DEMO_BASELINE';
