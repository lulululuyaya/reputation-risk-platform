package com.sunflower.reputationrisk.opinion.api;

import java.util.List;

public record OpinionPageResponse(List<OpinionSummaryResponse> items, PageInfoResponse page) { }
