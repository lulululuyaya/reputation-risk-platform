package com.sunflower.reputationrisk.event.aggregation;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGateway;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelRequest;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.time.LocalDateTime;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;

class ModelGatewayGreyZoneReviewServiceTest {
    @Test
    void invalidJsonDegradesToManualReviewInsteadOfAcceptingTheMatch() {
        EventAggregationProperties props = new EventAggregationProperties();
        props.setLlmReviewEnabled(true);
        ModelGateway gateway = request -> new ModelResponse("not json", "test-model", "test-v1", "req-1");
        ModelGatewayGreyZoneReviewService service = new ModelGatewayGreyZoneReviewService(provider(gateway), new ObjectMapper(), props);

        var result = service.review(content(1), content(2), explanation()).orElseThrow();

        assertThat(result.sameEvent()).isFalse();
        assertThat(result.manualReviewRequired()).isTrue();
        assertThat(result.degradationReason()).contains("JSON");
    }

    @Test
    void validSchemaIsReturnedWithModelAuditMetadata() {
        EventAggregationProperties props = new EventAggregationProperties();
        props.setLlmReviewEnabled(true);
        ModelGateway gateway = request -> new ModelResponse("""
                {"sameEvent":true,"confidence":0.82,"reasons":["业务问题一致"],"conflicts":[],"manualReviewRequired":false}
                """, "test-model", "test-v1", "req-1");
        ModelGatewayGreyZoneReviewService service = new ModelGatewayGreyZoneReviewService(provider(gateway), new ObjectMapper(), props);

        var result = service.review(content(1), content(2), explanation()).orElseThrow();

        assertThat(result.sameEvent()).isTrue();
        assertThat(result.confidence()).isEqualTo(0.82);
        assertThat(result.modelName()).isEqualTo("test-model");
        assertThat(result.promptVersion()).isEqualTo("event-grey-zone-review-v1");
    }

    @Test
    void gatewayTimeoutDegradesToManualReview() {
        EventAggregationProperties props = new EventAggregationProperties();
        props.setLlmReviewEnabled(true);
        props.setLlmMaxRetries(0);
        ModelGateway gateway = request -> { throw new RuntimeException(new TimeoutException("model timeout")); };
        ModelGatewayGreyZoneReviewService service = new ModelGatewayGreyZoneReviewService(provider(gateway), new ObjectMapper(), props);

        var result = service.review(content(1), content(2), explanation()).orElseThrow();

        assertThat(result.sameEvent()).isFalse();
        assertThat(result.manualReviewRequired()).isTrue();
        assertThat(result.degradationReason()).contains("model timeout");
    }

    private ObjectProvider<ModelGateway> provider(ModelGateway gateway) {
        return new ObjectProvider<>() { @Override public ModelGateway getObject() { return gateway; } };
    }
    private EventAggregationContent content(long id) {
        return new EventAggregationContent(id, "还款异常", "线上还款异常需要处理", null, "WEIBO", "REPAYMENT", "ISSUE_24",
                "RELEVANT", "MEDIUM", "HIGH", "还款异常", 0.8, 1, 1, LocalDateTime.of(2026, 7, 1, 0, 0), "TEST");
    }
    private MatchExplanation explanation() {
        return new MatchExplanation(0.5, true, true, 0.5, 1, false, java.util.List.of("ISSUE_CODE_MATCH"),
                "GRAY_ZONE", "MANUAL_REVIEW", 0.5, null, 0, 1, 0.8, false, null, null,
                false, null, null, null, null, null, null, 2L, java.util.Map.of("score", 0.5));
    }
}
