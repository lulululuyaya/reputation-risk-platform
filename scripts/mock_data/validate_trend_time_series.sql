-- Run against the local development database after the mock import and V9020.
-- Every query must return 0 rows, except the final coverage query which must return 5 rows.

SELECT 'negative metric' AS violation, public_id
FROM metric_snapshot
WHERE like_count < 0 OR favorite_count < 0 OR comment_count < 0 OR repost_count < 0 OR share_count < 0 OR view_count < 0;

SELECT 'duplicate content/time' AS violation, content_id, snapshot_at
FROM metric_snapshot
GROUP BY content_id, snapshot_at HAVING COUNT(*) > 1;

SELECT 'missing content' AS violation, snapshot.public_id
FROM metric_snapshot snapshot LEFT JOIN raw_public_opinion opinion ON opinion.id=snapshot.content_id
WHERE opinion.id IS NULL;

SELECT 'non-monotonic mock metric' AS violation, public_id
FROM (
  SELECT public_id,like_count,comment_count,share_count,view_count,
         LAG(like_count) OVER (PARTITION BY content_id ORDER BY snapshot_at,id) previous_like,
         LAG(comment_count) OVER (PARTITION BY content_id ORDER BY snapshot_at,id) previous_comment,
         LAG(share_count) OVER (PARTITION BY content_id ORDER BY snapshot_at,id) previous_share,
         LAG(view_count) OVER (PARTITION BY content_id ORDER BY snapshot_at,id) previous_view
  FROM metric_snapshot WHERE is_simulated=1
) ordered
WHERE like_count < previous_like OR comment_count < previous_comment OR share_count < previous_share OR view_count < previous_view;

SELECT 'untraceable prediction range' AS violation, prediction.public_id
FROM event_prediction_record prediction
WHERE prediction.data_start_time > prediction.data_end_time
   OR (prediction.snapshot_count > 0 AND (prediction.data_start_time IS NULL OR prediction.data_end_time IS NULL));

SELECT data_source,COUNT(*) AS point_count,COUNT(DISTINCT content_id) AS content_count
FROM metric_snapshot
WHERE data_version='SUNFLOWER_MOCK_DATA_V4'
GROUP BY data_source
HAVING COUNT(*) BETWEEN 48 AND 72;
