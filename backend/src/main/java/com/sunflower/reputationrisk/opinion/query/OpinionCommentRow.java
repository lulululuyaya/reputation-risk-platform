package com.sunflower.reputationrisk.opinion.query;

import java.time.LocalDateTime;

public record OpinionCommentRow(String commentId, String parentCommentId, String rootCommentId, Integer level,
                                String sourceCommentId, String content, LocalDateTime publishedAt,
                                String publisherName, String publisherType) { }
