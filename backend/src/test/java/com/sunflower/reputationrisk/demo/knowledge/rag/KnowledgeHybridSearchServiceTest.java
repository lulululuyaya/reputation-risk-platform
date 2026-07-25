package com.sunflower.reputationrisk.demo.knowledge.rag;

import com.sunflower.reputationrisk.demo.knowledge.KnowledgeGovernanceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class KnowledgeHybridSearchServiceTest {
    private final KnowledgeGovernanceService rule = mock(KnowledgeGovernanceService.class);
    private final KnowledgeVectorSearchService vector = mock(KnowledgeVectorSearchService.class);
    private final KnowledgeVectorIndexService index = mock(KnowledgeVectorIndexService.class);
    private final RagProperties properties = new RagProperties();
    private final KnowledgeHybridSearchService service = new KnowledgeHybridSearchService(rule, vector, index, properties);

    @BeforeEach
    void setUp() {
        properties.setFinalTopK(5);
        when(vector.available()).thenReturn(true);
        when(index.status()).thenReturn(Map.of("indexReady", true, "embeddingModel", "test-model"));
    }

    @Test
    void aggregatesMultipleChunksByTypeAndPublicId() {
        when(rule.search(any())).thenReturn(mysql(List.of(row("caseId", "CASE-001", .4)), List.of()));
        when(vector.search(any(), any())).thenReturn(result(List.of(
                hit("CASE", "CASE-001", "CASE_BACKGROUND", .82, "背景命中"),
                hit("CASE", "CASE-001", "CASE_HANDLING", .88, "处置命中"),
                hit("CASE", "CASE-001", "CASE_RESULT", .80, "结果命中")
        ), 3, 3, false));

        Map<String, Object> response = service.search(Map.of("query", "争议处置"));
        List<Map<String, Object>> cases = rows(response, "cases");

        assertThat(cases).hasSize(1);
        assertThat(cases.getFirst().get("vectorScore")).isEqualTo(.88);
        assertThat(cases.getFirst().get("matchedChunks")).isEqualTo(List.of("CASE_BACKGROUND", "CASE_HANDLING", "CASE_RESULT"));
        assertThat(cases.getFirst().get("matchReasons")).isEqualTo(List.of("背景命中", "处置命中", "结果命中"));
        assertThat(response.get("aggregatedKnowledgeCount")).isEqualTo(1);
    }

    @Test
    void limitsCasesAndSopsSeparatelyAndOrdersByFinalScore() {
        List<Map<String, Object>> cases = numberedRows("caseId", "CASE-", 8);
        List<Map<String, Object>> sops = numberedRows("sopId", "SOP-", 7);
        when(rule.search(any())).thenReturn(mysql(cases, sops));
        when(vector.search(any(), any())).thenReturn(result(List.of(), 0, 0, false));

        Map<String, Object> response = service.search(Map.of("query", "test"));

        assertThat(rows(response, "cases")).hasSize(5).extracting(v -> v.get("caseId"))
                .containsExactly("CASE-001", "CASE-002", "CASE-003", "CASE-004", "CASE-005");
        assertThat(rows(response, "sops")).hasSize(5).extracting(v -> v.get("sopId"))
                .containsExactly("SOP-001", "SOP-002", "SOP-003", "SOP-004", "SOP-005");
    }

    @Test
    void returnsOnlyKnowledgeRemainingAfterBusinessFiltering() {
        when(rule.search(any())).thenReturn(mysql(
                List.of(row("caseId", "CASE-001", .5)),
                List.of(row("sopId", "SOP-001", .4))));
        when(vector.search(any(), any())).thenReturn(result(List.of(
                hit("CASE", "CASE-001", "CASE_BACKGROUND", .8, "背景命中"),
                hit("SOP", "SOP-001", "SOP_STEP", .7, "步骤命中")
        ), 15, 2, false));

        Map<String, Object> response = service.search(Map.of("issueCode", "ISSUE-1"));

        assertThat(rows(response, "cases")).hasSize(1);
        assertThat(rows(response, "sops")).hasSize(1);
        assertThat(response).containsEntry("candidateChunkCount", 15).containsEntry("filteredChunkCount", 2);
    }

    @Test
    void fallsBackToMysqlWhenVectorSearchFails() {
        when(rule.search(any())).thenReturn(mysql(
                List.of(row("caseId", "CASE-001", .6)),
                List.of(row("sopId", "SOP-001", .5))));
        when(vector.search(any(), any())).thenReturn(result(List.of(), 0, 0, true));

        Map<String, Object> response = service.search(Map.of("query", "test"));

        assertThat(response).containsEntry("fallbackUsed", true).containsEntry("retrievalMode", "MYSQL_FILTER_KEYWORD");
        assertThat(rows(response, "cases").getFirst()).containsEntry("vectorScore", null).containsEntry("finalScore", .6);
        assertThat(rows(response, "sops")).hasSize(1);
    }

    @Test
    void usesPublicIdAsStableTieBreaker() {
        when(rule.search(any())).thenReturn(mysql(List.of(
                row("caseId", "CASE-003", .5), row("caseId", "CASE-001", .5), row("caseId", "CASE-002", .5)
        ), List.of()));
        when(vector.search(any(), any())).thenReturn(result(List.of(), 0, 0, false));

        assertThat(rows(service.search(Map.of("query", "test")), "cases")).extracting(v -> v.get("caseId"))
                .containsExactly("CASE-001", "CASE-002", "CASE-003");
    }

    @Test
    void keepsCaseAndSopWithSamePublicIdSeparate() {
        when(rule.search(any())).thenReturn(mysql(
                List.of(row("caseId", "SHARED-001", .4)), List.of(row("sopId", "SHARED-001", .4))));
        when(vector.search(any(), any())).thenReturn(result(List.of(
                hit("CASE", "SHARED-001", "CASE_RESULT", .9, "案例命中"),
                hit("SOP", "SHARED-001", "SOP_STEP", .7, "流程命中")
        ), 2, 2, false));

        Map<String, Object> response = service.search(Map.of("query", "test"));

        assertThat(rows(response, "cases").getFirst().get("vectorScore")).isEqualTo(.9);
        assertThat(rows(response, "sops").getFirst().get("vectorScore")).isEqualTo(.7);
    }

    private static KnowledgeVectorSearchService.VectorSearchResult result(List<Map<String, Object>> hits, int candidateCount, int filteredCount, boolean failed) {
        return new KnowledgeVectorSearchService.VectorSearchResult(hits, candidateCount, filteredCount, failed);
    }

    private static Map<String, Object> mysql(List<Map<String, Object>> cases, List<Map<String, Object>> sops) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("retrievalMode", "MYSQL_FILTER_KEYWORD");
        value.put("scoreType", "RULE_BASED");
        value.put("cases", cases);
        value.put("sops", sops);
        return value;
    }

    private static List<Map<String, Object>> numberedRows(String idKey, String prefix, int count) {
        List<Map<String, Object>> values = new ArrayList<>();
        for (int i = 1; i <= count; i++) values.add(row(idKey, prefix + "%03d".formatted(i), 1d - i / 100d));
        return values;
    }

    private static Map<String, Object> row(String idKey, String id, double score) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put(idKey, id);
        value.put("score", score);
        value.put("matchReasons", new ArrayList<String>());
        return value;
    }

    private static Map<String, Object> hit(String type, String id, String chunk, double score, String reason) {
        return Map.of("knowledgeType", type, "knowledgePublicId", id, "matchedChunk", chunk,
                "vectorScore", score, "matchingReason", reason, "documentId", type + ":" + id + ":" + chunk);
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> rows(Map<String, Object> response, String key) {
        return (List<Map<String, Object>>) response.get(key);
    }
}
