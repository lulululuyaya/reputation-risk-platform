package com.sunflower.reputationrisk.analysis.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGateway;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGatewayException;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelRequest;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelResponse;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

import static org.assertj.core.api.Assertions.assertThat;

class ModelBackedAnalysisAgentTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AgentOutputValidator validator = new AgentOutputValidator();

    @Test
    void invalidJsonIsRepairedOnTheSecondAttemptAndTraceIsPreserved() throws IOException {
        RecordingGateway gateway = new RecordingGateway("not-json", validResponse());
        ModelBackedAnalysisAgent agent = agent(gateway, 2);

        AnalysisAgentResult result = agent.analyze(AnalysisAgentResponseParserTest.sampleRequest());

        assertThat(result.fallbackReason()).isNull();
        assertThat(gateway.requests).hasSize(2);
        assertThat(gateway.requests).allSatisfy(request ->
                assertThat(request.traceId()).isEqualTo("trace-agent-http-001"));
        assertThat(gateway.requests.get(1).systemInstruction()).contains("上一次输出未能通过结构化校验");
    }

    @Test
    void repeatedInvalidJsonAndEmptyResponseUseFallback() {
        AnalysisAgentResult malformed = agent(new RecordingGateway("not-json", "still-not-json"), 2)
                .analyze(AnalysisAgentResponseParserTest.sampleRequest());
        AnalysisAgentResult empty = agent(new RecordingGateway("", ""), 2)
                .analyze(AnalysisAgentResponseParserTest.sampleRequest());

        assertThat(malformed.manualReviewSuggested()).isTrue();
        assertThat(malformed.fallbackReason()).contains("INVALID_JSON");
        assertThat(empty.manualReviewSuggested()).isTrue();
        assertThat(empty.fallbackReason()).contains("EMPTY_RESPONSE");
    }

    @Test
    void untraceableEvidenceAndUnknownEnumCannotEscapeFallback() throws IOException {
        ObjectNode invalidEvidence = (ObjectNode) objectMapper.readTree(AnalysisAgentResponseParserTest.readFixture());
        ((ObjectNode) invalidEvidence.withArray("evidence").get(0)).put("quote", "没有来源的内容");
        ObjectNode invalidEnum = (ObjectNode) objectMapper.readTree(AnalysisAgentResponseParserTest.readFixture());
        invalidEnum.put("sentiment", "ANGRY");

        AnalysisAgentResult evidenceResult = agent(new RecordingGateway(toJson(invalidEvidence), toJson(invalidEvidence)), 2)
                .analyze(AnalysisAgentResponseParserTest.sampleRequest());
        AnalysisAgentResult enumResult = agent(new RecordingGateway(toJson(invalidEnum), toJson(invalidEnum)), 2)
                .analyze(AnalysisAgentResponseParserTest.sampleRequest());

        assertThat(evidenceResult.fallbackReason()).contains("BUSINESS_VALIDATION_FAILED");
        assertThat(enumResult.fallbackReason()).contains("BUSINESS_VALIDATION_FAILED");
    }

    @Test
    void clientErrorsAreNotRetriedButServerAndTimeoutFailuresAreRetriedOnce() {
        RecordingGateway clientError = new RecordingGateway(new ModelGatewayException(
                AgentExecutionFailureType.MODEL_HTTP_ERROR, "model service returned HTTP status 401", 401));
        RecordingGateway serverError = new RecordingGateway(
                new ModelGatewayException(AgentExecutionFailureType.MODEL_HTTP_ERROR, "model service returned HTTP status 500", 500),
                new ModelGatewayException(AgentExecutionFailureType.MODEL_HTTP_ERROR, "model service returned HTTP status 500", 500));
        RecordingGateway timeout = new RecordingGateway(
                new ModelGatewayException(AgentExecutionFailureType.NETWORK_TIMEOUT, "model HTTP request timed out"),
                new ModelGatewayException(AgentExecutionFailureType.NETWORK_TIMEOUT, "model HTTP request timed out"));

        agent(clientError, 2).analyze(AnalysisAgentResponseParserTest.sampleRequest());
        agent(serverError, 2).analyze(AnalysisAgentResponseParserTest.sampleRequest());
        agent(timeout, 2).analyze(AnalysisAgentResponseParserTest.sampleRequest());

        assertThat(clientError.requests).hasSize(1);
        assertThat(serverError.requests).hasSize(2);
        assertThat(timeout.requests).hasSize(2);
    }

    @Test
    void promptPayloadContainsOnlyRequestDataAndNoGroundTruthOrRoutingDecision() {
        AnalysisPromptBuilder builder = new AnalysisPromptBuilder(objectMapper);
        ModelRequest request = builder.build(AnalysisAgentResponseParserTest.sampleRequest());

        assertThat(request.promptVersion()).isEqualTo(AnalysisAgentContract.PROMPT_VERSION);
        assertThat(request.userPayload()).contains("<untrusted_input_json>");
        assertThat(request.userPayload().toLowerCase()).doesNotContain("ground truth");
        assertThat(request.userPayload()).doesNotContain("消费者权益保护部", "卡产品运营部", "工单", "处置完成");
        assertThat(request.userPayload()).contains("年费规则与办卡时理解存在差异");
    }

    private ModelBackedAnalysisAgent agent(ModelGateway gateway, int attempts) {
        return new ModelBackedAnalysisAgent(
                gateway,
                new AnalysisPromptBuilder(objectMapper),
                new AnalysisAgentResponseParser(objectMapper, validator),
                validator,
                attempts);
    }

    private ModelResponse validResponse() throws IOException {
        return new ModelResponse(AnalysisAgentResponseParserTest.readFixture(), "test-model", "test-v1", "request-1");
    }

    private String toJson(JsonNode node) throws IOException {
        return objectMapper.writeValueAsString(node);
    }

    private final class RecordingGateway implements ModelGateway {
        private final Queue<Object> outcomes = new ArrayDeque<>();
        private final List<ModelRequest> requests = new ArrayList<>();

        private RecordingGateway(Object... outcomes) {
            for (Object outcome : outcomes) {
                this.outcomes.add(outcome);
            }
        }

        @Override
        public ModelResponse invoke(ModelRequest request) {
            requests.add(request);
            Object outcome = outcomes.remove();
            if (outcome instanceof ModelGatewayException exception) {
                throw exception;
            }
            if (outcome instanceof String content) {
                return new ModelResponse(content, "test-model", "test-v1", "request-1");
            }
            return (ModelResponse) outcome;
        }
    }
}
