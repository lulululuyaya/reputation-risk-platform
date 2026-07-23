package com.sunflower.reputationrisk.mock.query;

import java.time.LocalDateTime;

public record MockCommentRow(Long id, Long parentCommentId, Long rootCommentId, Integer commentLevel, String sourceCommentId,
                             String content, LocalDateTime publishedAt, String publisherName, String publisherTypeCode) { }
