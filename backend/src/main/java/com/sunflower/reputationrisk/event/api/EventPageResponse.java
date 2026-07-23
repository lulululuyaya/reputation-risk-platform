package com.sunflower.reputationrisk.event.api;

import com.sunflower.reputationrisk.opinion.api.PageInfoResponse;
import java.util.List;

public record EventPageResponse(List<EventSummaryResponse> items, PageInfoResponse page) { }
