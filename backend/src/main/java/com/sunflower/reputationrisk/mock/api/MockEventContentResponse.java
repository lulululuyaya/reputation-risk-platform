package com.sunflower.reputationrisk.mock.api;

public record MockEventContentResponse(String relationType, String propagationStage, Boolean primary,
                                       MockOpinionResponse opinion) { }
