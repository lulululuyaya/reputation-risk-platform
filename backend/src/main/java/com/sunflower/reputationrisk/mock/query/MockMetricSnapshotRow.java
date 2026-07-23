package com.sunflower.reputationrisk.mock.query;

import java.time.LocalDateTime;

public record MockMetricSnapshotRow(Long id, LocalDateTime snapshotAt, Long likeCount, Long favoriteCount,
                                    Long commentCount, Long repostCount, Long shareCount, Long viewCount) { }
