package com.sunflower.reputationrisk.mock.api;

import java.util.List;

public record MockPageResponse<T>(List<T> items, int page, int size, long total) { }
