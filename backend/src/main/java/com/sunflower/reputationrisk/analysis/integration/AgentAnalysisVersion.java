package com.sunflower.reputationrisk.analysis.integration;

/** Immutable persistence identity for Agent semantic analysis rows. */
public final class AgentAnalysisVersion {
    public static final int SEQUENCE = 1;
    public static final String KEY = "llm-analysis-v1";
    public static final String SOURCE = "MODEL";
    public static final String LABEL_VERSION = "content-analysis-v1";

    private AgentAnalysisVersion() {
    }
}
