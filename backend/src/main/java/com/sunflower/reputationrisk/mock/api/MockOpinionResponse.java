package com.sunflower.reputationrisk.mock.api;

import java.time.LocalDateTime;

public record MockOpinionResponse(Long id, String sourceContentId, String title, String content, String contentType,
                                  String sourceUrl, String mediaType, LocalDateTime publishedAt, LocalDateTime collectedAt,
                                  MockPlatformResponse platform, MockPublisherResponse publisher,
                                  MockGroundTruthResponse groundTruth) { }
