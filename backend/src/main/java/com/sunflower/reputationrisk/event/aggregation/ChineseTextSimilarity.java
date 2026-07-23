package com.sunflower.reputationrisk.event.aggregation;

import java.util.HashSet;
import java.util.Set;

/** Dependency-free normalized character-trigram Jaccard similarity. */
final class ChineseTextSimilarity {
    double score(String left, String right) {
        String a = normalize(left), b = normalize(right);
        if (a.isEmpty() || b.isEmpty()) return 0d;
        if (a.equals(b)) return 1d;
        Set<String> leftTokens = ngrams(a), rightTokens = ngrams(b);
        Set<String> union = new HashSet<>(leftTokens); union.addAll(rightTokens);
        Set<String> intersection = new HashSet<>(leftTokens); intersection.retainAll(rightTokens);
        return union.isEmpty() ? 0d : (double) intersection.size() / union.size();
    }
    private String normalize(String value) { return value == null ? "" : value.replaceAll("[\\p{Punct}\\s]+", "").toLowerCase(); }
    private Set<String> ngrams(String value) {
        Set<String> tokens = new HashSet<>();
        if (value.length() < 3) { tokens.add(value); return tokens; }
        for (int index = 0; index <= value.length() - 3; index++) tokens.add(value.substring(index, index + 3));
        return tokens;
    }
}
