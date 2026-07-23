package com.sunflower.reputationrisk.mock.api;

import java.time.LocalDateTime;

public record MockCommentResponse(Long id, Long parentCommentId, Long rootCommentId, Integer level,
                                  String sourceCommentId, String content, LocalDateTime publishedAt,
                                  String publisherName, String publisherType) { }
