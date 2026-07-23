package com.sunflower.reputationrisk.analysis.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

public class AnalysisAgentResponseParserTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AgentOutputValidator validator = new AgentOutputValidator();
    private final AnalysisAgentResponseParser parser = new AnalysisAgentResponseParser(objectMapper, validator);
    private AnalysisAgentRequest request;
    private String validJson;

    @BeforeEach
    void setUp() throws IOException {
        request = sampleRequest();
        validJson = readFixture();
    }

    @Test
    void acceptsPureJsonAndMarkdownJsonFence() {
        AnalysisAgentParseResult pure = parser.parse(request, response(validJson));
        AnalysisAgentParseResult fenced = parser.parse(request, response("```json\n" + validJson + "\n```"));

        assertThat(pure.isSuccess()).isTrue();
        assertThat(fenced.isSuccess()).isTrue();
        assertThat(fenced.result()).isEqualTo(pure.result());
    }

    @Test
    void rejectsTextOutsideJsonObjectOrFence() {
        AnalysisAgentParseResult parsed = parser.parse(request, response("分析如下：\n" + validJson));

        assertThat(parsed.isSuccess()).isFalse();
        assertThat(parsed.failure().type()).isEqualTo(AgentExecutionFailureType.INVALID_JSON);
    }

    @Test
    void rejectsMissingAndUnknownSchemaFieldsBeforeBusinessAcceptance() throws IOException {
        ObjectNode missing = (ObjectNode) objectMapper.readTree(validJson);
        missing.remove("modelName");
        ObjectNode unknown = (ObjectNode) objectMapper.readTree(validJson);
        unknown.put("providerReasoning", "uncontracted");

        assertThat(parser.parse(request, response(objectMapper.writeValueAsString(missing))).failure().type())
                .isEqualTo(AgentExecutionFailureType.SCHEMA_VALIDATION_FAILED);
        assertThat(parser.parse(request, response(objectMapper.writeValueAsString(unknown))).failure().type())
                .isEqualTo(AgentExecutionFailureType.SCHEMA_VALIDATION_FAILED);
    }

    @Test
    void rejectsUnknownEnumAndUntraceableEvidenceAsBusinessFailures() throws IOException {
        ObjectNode enumResult = (ObjectNode) objectMapper.readTree(validJson);
        enumResult.put("sentiment", "ANGRY");
        ObjectNode evidenceResult = (ObjectNode) objectMapper.readTree(validJson);
        ((ObjectNode) evidenceResult.withArray("evidence").get(0)).put("quote", "不存在的证据");

        assertThat(parser.parse(request, response(objectMapper.writeValueAsString(enumResult))).failure().type())
                .isEqualTo(AgentExecutionFailureType.BUSINESS_VALIDATION_FAILED);
        assertThat(parser.parse(request, response(objectMapper.writeValueAsString(evidenceResult))).failure().type())
                .isEqualTo(AgentExecutionFailureType.BUSINESS_VALIDATION_FAILED);
    }

    @Test
    void emptyTextIsAnExplicitFailure() {
        AnalysisAgentParseResult parsed = parser.parse(request, response("  "));

        assertThat(parsed.isSuccess()).isFalse();
        assertThat(parsed.failure().type()).isEqualTo(AgentExecutionFailureType.EMPTY_RESPONSE);
    }

    private ModelResponse response(String content) {
        return new ModelResponse(content, "local-test-model", "test-v1", "request-1");
    }

    public static AnalysisAgentRequest sampleRequest() {
        return new AnalysisAgentRequest(
                "CONTENT-SUNFLOWER_MOCK_DATA_V1-200001",
                "XIAOHONGSHU",
                "GENERAL_USER",
                "关于信用卡年费的一次记录",
                "我发现年费规则与办卡时理解存在差异，希望获得说明。",
                "多条评论希望解释收费依据。",
                LocalDateTime.of(2026, 7, 20, 12, 0),
                new LatestMetrics(LocalDateTime.of(2026, 7, 20, 12, 0), 12, 4, 1, 1, 100),
                "trace-agent-http-001");
    }

    public static String readFixture() throws IOException {
        try (InputStream input = AnalysisAgentResponseParserTest.class.getClassLoader()
                .getResourceAsStream("analysis-agent/fixtures/valid-content-analysis-result.json")) {
            if (input == null) {
                throw new IOException("analysis result fixture is missing");
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
