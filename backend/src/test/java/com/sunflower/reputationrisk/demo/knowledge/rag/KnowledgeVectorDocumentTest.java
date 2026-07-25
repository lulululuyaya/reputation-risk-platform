package com.sunflower.reputationrisk.demo.knowledge.rag;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class KnowledgeVectorDocumentTest {
    @Test
    void keepsStableIdAndChromaScalarMetadata() {
        KnowledgeVectorDocument document = KnowledgeVectorDocument.of("CASE", "CASE-001", "CVER-001",
                "CASE_HANDLING", 4, "处置内容", Map.of(
                        "knowledgeType", "CASE", "riskLevels", "HIGH|CRITICAL", "chunkOrder", 4));

        assertThat(document.documentId()).isEqualTo("CASE-001:CVER-001:CASE_HANDLING:4");
        assertThat(document.document().getMetadata()).containsEntry("riskLevels", "HIGH|CRITICAL")
                .containsEntry("fingerprint", document.fingerprint());
        assertThat(document.document().getMetadata().values()).allMatch(value ->
                value instanceof String || value instanceof Number || value instanceof Boolean);
    }
}
