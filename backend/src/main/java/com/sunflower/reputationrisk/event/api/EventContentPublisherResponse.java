package com.sunflower.reputationrisk.event.api;

public record EventContentPublisherResponse(String name, String type, Boolean verified, Long followerCount) { }
