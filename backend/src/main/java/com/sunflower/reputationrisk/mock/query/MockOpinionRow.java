package com.sunflower.reputationrisk.mock.query;

import java.time.LocalDateTime;

public record MockOpinionRow(Long id, String sourceContentId, String title, String contentText, String contentTypeCode,
                             String sourceUrl, String mediaTypeCode, LocalDateTime publishedAt, LocalDateTime collectedAt,
                             String platformCode, String platformName, String platformNatureCode, Long publisherId,
                             String publisherName, String publisherTypeCode, Boolean publisherVerified, Long followerCount) { }
