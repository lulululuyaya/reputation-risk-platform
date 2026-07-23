package com.sunflower.reputationrisk.mock.api;

import java.util.List;

public record MockEventDetailResponse(MockEventResponse event, List<MockEventContentResponse> relatedOpinions) { }
