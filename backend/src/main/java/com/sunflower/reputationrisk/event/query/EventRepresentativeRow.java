package com.sunflower.reputationrisk.event.query;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record EventRepresentativeRow(String contentId, String title, String contentText, String platformCode,
                              LocalDateTime publishedAt, BigDecimal analysisConfidence) { }
