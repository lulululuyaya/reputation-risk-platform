package com.sunflower.reputationrisk.analysis.integration;

/** Explicitly controls whether an M2 batch is a reproducible full rerun or a cost-saving resume. */
public enum AgentAnalysisRunMode {
    ALL,
    MISSING_ONLY,
    /** Reprocesses only caller-provided persisted IDs; intended for a bounded demo-quality rerun. */
    EXPLICIT_IDS
}
