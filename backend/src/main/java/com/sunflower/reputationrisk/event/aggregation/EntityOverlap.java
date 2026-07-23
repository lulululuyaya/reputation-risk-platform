package com.sunflower.reputationrisk.event.aggregation;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class EntityOverlap {
    private static final Pattern TOKEN = Pattern.compile("[\\p{IsHan}A-Za-z0-9]{2,18}");
    double score(EventAggregationContent left, EventAggregationContent right) {
        Set<String> a = extract(left.comparableText()), b = extract(right.comparableText());
        if (a.isEmpty() || b.isEmpty()) return 0d;
        Set<String> intersection = new LinkedHashSet<>(a); intersection.retainAll(b);
        Set<String> union = new LinkedHashSet<>(a); union.addAll(b);
        return union.isEmpty() ? 0d : (double) intersection.size() / union.size();
    }
    private Set<String> extract(String text) {
        Set<String> result = new LinkedHashSet<>();
        if (text == null) return result;
        Matcher matcher = TOKEN.matcher(text);
        while (matcher.find()) {
            String value = matcher.group().toLowerCase();
            if (value.length() >= 2 && !stop(value)) result.add(value);
        }
        return result;
    }
    private boolean stop(String value) {
        return Set.of("这个", "那个", "我们", "你们", "他们", "可以", "没有", "已经", "正在", "需要", "处理", "问题", "情况").contains(value);
    }
}
