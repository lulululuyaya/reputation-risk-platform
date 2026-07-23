package com.sunflower.reputationrisk.mock.api;

import java.time.LocalDateTime;

public record MockMetricResponse(Long id, LocalDateTime snapshotAt, Long likeCount, Long favoriteCount,
                                 Long commentCount, Long repostCount, Long shareCount, Long viewCount) { }
