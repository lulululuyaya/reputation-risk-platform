package com.sunflower.reputationrisk.analysis.agent;

/** Semantic understanding boundary. Implementations must not write data or invoke routing/workflow decisions. */
public interface AnalysisAgent {

    AnalysisAgentResult analyze(AnalysisAgentRequest request);
}
