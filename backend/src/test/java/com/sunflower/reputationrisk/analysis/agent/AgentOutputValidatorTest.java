package com.sunflower.reputationrisk.analysis.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.RecordComponent;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

class AgentOutputValidatorTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AgentOutputValidator validator = new AgentOutputValidator();
    private AnalysisAgentRequest request;

    @BeforeEach
    void setUp() {
        request = new AnalysisAgentRequest(
                "CONTENT-SUNFLOWER_MOCK_DATA_V1-200001",
                "XIAOHONGSHU",
                "GENERAL_USER",
                "关于信用卡年费的一次记录",
                "我发现年费规则与办卡时理解存在差异，希望获得说明。",
                "多条评论希望解释收费依据。",
                LocalDateTime.of(2026, 7, 20, 12, 0),
                new LatestMetrics(LocalDateTime.of(2026, 7, 20, 12, 0), 12, 4, 1, 1, 100),
                "trace-agent-contract-001");
    }

    @Test
    void parsesAndAcceptsLegalAgentJson() throws IOException {
        AnalysisAgentResult result = readFixture();

        assertThat(validator.validate(request, result).isValid()).isTrue();
        assertThat(result.issueCodeCandidates()).containsExactly("ISSUE_01", "FEE_NOTICE_DISPUTE");
    }

    @Test
    void rejectsMissingRequiredField() throws IOException {
        AnalysisAgentResult result = mutate(node -> node.remove("modelName"));

        assertThat(validator.validate(request, result).errors())
                .anySatisfy(error -> assertThat(error.code()).isEqualTo("REQUIRED_FIELD_MISSING"));
    }

    @Test
    void rejectsOutOfRangeConfidence() throws IOException {
        AnalysisAgentResult result = mutate(node -> node.put("confidence", 1.01d));

        assertThat(validator.validate(request, result).errors())
                .anySatisfy(error -> assertThat(error.field()).isEqualTo("confidence"));
    }

    @Test
    void rejectsUnknownControlledValue() throws IOException {
        AnalysisAgentResult result = mutate(node -> node.put("sentiment", "ANGRY"));

        assertThat(validator.validate(request, result).errors())
                .anySatisfy(error -> assertThat(error.code()).isEqualTo("UNKNOWN_SENTIMENT"));
    }

    @Test
    void rejectsRelevantResultWithoutBusinessCategory() throws IOException {
        AnalysisAgentResult result = mutate(node -> node.putNull("businessCategoryCandidate"));

        assertThat(validator.validate(request, result).errors())
                .anySatisfy(error -> assertThat(error.code()).isEqualTo("BUSINESS_CATEGORY_REQUIRED"));
    }

    @Test
    void rejectsUnknownBusinessCategory() throws IOException {
        AnalysisAgentResult result = mutate(node -> node.put("businessCategoryCandidate", "ANNUAL_FEE"));

        assertThat(validator.validate(request, result).errors())
                .anySatisfy(error -> assertThat(error.code()).isEqualTo("UNKNOWN_BUSINESS_CATEGORY"));
    }

    @Test
    void rejectsDuplicateIssueCodeCandidates() throws IOException {
        AnalysisAgentResult result = mutate(node -> node.withArray("issueCodeCandidates").add("ISSUE_01"));

        assertThat(validator.validate(request, result).errors())
                .anySatisfy(error -> assertThat(error.code()).isEqualTo("ISSUE_CODE_DUPLICATE"));
    }

    @Test
    void rejectsEvidenceThatCannotBeTracedToInput() throws IOException {
        AnalysisAgentResult result = mutate(node -> ((ObjectNode) node.withArray("evidence").get(0)).put("quote", "输入中不存在的引文"));

        assertThat(validator.validate(request, result).errors())
                .anySatisfy(error -> assertThat(error.code()).isEqualTo("EVIDENCE_NOT_TRACEABLE"));
    }

    @Test
    void rejectsDepartmentOutput() throws IOException {
        AnalysisAgentResult result = mutate(node -> node.put("coreAppeal", "请卡产品运营部处理年费问题"));

        assertThat(validator.validate(request, result).errors())
                .anySatisfy(error -> assertThat(error.code()).isEqualTo("DEPARTMENT_OUTPUT_FORBIDDEN"));
    }

    @Test
    void rejectsWorkflowConclusion() throws IOException {
        AnalysisAgentResult result = mutate(node -> node.put("coreAppeal", "请立即创建工单并宣布处置完成"));

        assertThat(validator.validate(request, result).errors())
                .anySatisfy(error -> assertThat(error.code()).isEqualTo("WORKFLOW_OUTPUT_FORBIDDEN"));
    }

    @Test
    void rejectsOfficialResponseWithoutCorrespondingContentEvidence() throws IOException {
        AnalysisAgentResult result = mutate(node -> {
            node.put("officialResponse", true);
            ObjectNode evidence = (ObjectNode) node.withArray("evidence").get(0);
            evidence.put("evidenceType", "COMMENT_SUMMARY_QUOTE");
            evidence.put("sourceType", "COMMENT_SUMMARY");
            evidence.put("quote", "希望解释收费依据");
        });

        assertThat(validator.validate(request, result).errors())
                .anySatisfy(error -> assertThat(error.code()).isEqualTo("OFFICIAL_RESPONSE_EVIDENCE_REQUIRED"));
    }

    @Test
    void rejectsIrrelevantResultWithDeterministicRiskSignal() throws IOException {
        AnalysisAgentResult result = mutate(node -> node.put("relevant", false));

        assertThat(validator.validate(request, result).errors())
                .anySatisfy(error -> assertThat(error.code()).isEqualTo("IRRELEVANT_HIGH_RISK_FORBIDDEN"));
    }

    @Test
    void fixtureAgentReturnsStableValidatedResult() {
        FixtureAnalysisAgent agent = FixtureAnalysisAgent.fromClasspath(objectMapper, validator,
                "analysis-agent/fixtures/valid-content-analysis-result.json");

        AnalysisAgentResult first = agent.analyze(request);
        AnalysisAgentResult second = agent.analyze(request);

        assertThat(first).isEqualTo(second);
        assertThat(first.modelName()).isEqualTo("fixture-agent");
    }

    @Test
    void fallbackAgentRequiresHumanReviewWithoutInventingSignalsOrEvidence() {
        AnalysisAgentResult result = new FallbackAnalysisAgent(validator).analyze(request);

        assertThat(result.manualReviewSuggested()).isTrue();
        assertThat(result.confidence()).isZero();
        assertThat(result.issueCodeCandidates()).isEmpty();
        assertThat(result.evidence()).isEmpty();
        assertThat(result.semanticRiskSignals().evidenceReliability()).isZero();
        assertThat(result.fallbackReason()).contains("降级");
        assertThat(validator.validate(request, result).isValid()).isTrue();
    }

    @Test
    void requestContractContainsNoGroundTruth() {
        List<String> componentNames = List.of(AnalysisAgentRequest.class.getRecordComponents()).stream()
                .map(RecordComponent::getName)
                .toList();

        assertThat(componentNames).noneMatch(name -> name.toLowerCase().contains("ground"));
    }

    @Test
    void promptAndSchemaUseSameV1PromptVersion() throws IOException {
        String prompt = readResource("prompts/content-analysis-agent-v1.txt");
        JsonNode schema = objectMapper.readTree(readResource("schemas/content-analysis-agent-v1.schema.json"));

        assertThat(prompt).contains(AnalysisAgentContract.PROMPT_VERSION);
        assertThat(schema.path("$id").asText()).isEqualTo("content-analysis-agent-v1.schema.json");
        assertThat(schema.path("properties").path("promptVersion").path("const").asText())
                .isEqualTo(AnalysisAgentContract.PROMPT_VERSION);
    }

    private AnalysisAgentResult mutate(Consumer<ObjectNode> mutation) throws IOException {
        ObjectNode node = (ObjectNode) objectMapper.readTree(readResource("analysis-agent/fixtures/valid-content-analysis-result.json"));
        mutation.accept(node);
        return objectMapper.treeToValue(node, AnalysisAgentResult.class);
    }

    private AnalysisAgentResult readFixture() throws IOException {
        return objectMapper.readValue(readResource("analysis-agent/fixtures/valid-content-analysis-result.json"), AnalysisAgentResult.class);
    }

    private String readResource(String path) throws IOException {
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream(path)) {
            if (stream == null) {
                throw new IOException("missing test resource: " + path);
            }
            return new String(stream.readAllBytes());
        }
    }
}
