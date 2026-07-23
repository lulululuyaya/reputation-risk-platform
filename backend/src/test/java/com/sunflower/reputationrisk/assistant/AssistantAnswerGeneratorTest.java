package com.sunflower.reputationrisk.assistant;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelResponse;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGatewayException;
import com.sunflower.reputationrisk.analysis.agent.AgentExecutionFailureType;
import com.sunflower.reputationrisk.assistant.api.AssistantTool;
import com.sunflower.reputationrisk.assistant.api.AssistantToolData;
import com.sunflower.reputationrisk.assistant.api.AssistantToolResult;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AssistantAnswerGeneratorTest {
    @Test
    void acceptsOnlyTheExpectedModelJsonAndFallsBackForTimeoutOrInvalidStructure() {
        AssistantProperties properties = new AssistantProperties(); properties.setModelEnabled(true);
        var valid = new AssistantAnswerGenerator(properties,
                () -> request -> new ModelResponse("{\"answer\":\"模型回答\"}", "test", "v1", "req"), new ObjectMapper());
        assertThat(valid.generate("状态", List.of(result())).answer()).isEqualTo("模型回答");

        var leaking = new AssistantAnswerGenerator(properties,
                () -> request -> new ModelResponse("{\"answer\":\"当前状态为 NEW，风险为 HIGH\"}", "test", "v1", "req"), new ObjectMapper());
        assertThat(leaking.generate("状态", List.of(result())).failureType()).isEqualTo("MODEL_INVALID_STRUCTURE");

        var timeout = new AssistantAnswerGenerator(properties, () -> request -> { throw new RuntimeException("timeout"); }, new ObjectMapper());
        assertThat(timeout.generate("状态", List.of(result())).failureType()).isEqualTo("MODEL_UNAVAILABLE");

        var gatewayTimeout = new AssistantAnswerGenerator(properties, () -> request -> {
            throw new ModelGatewayException(AgentExecutionFailureType.NETWORK_TIMEOUT, "safe timeout");
        }, new ObjectMapper());
        assertThat(gatewayTimeout.generate("状态", List.of(result())).failureType()).isEqualTo("MODEL_NETWORK_TIMEOUT");

        var invalid = new AssistantAnswerGenerator(properties,
                () -> request -> new ModelResponse("{\"text\":\"wrong\"}", "test", "v1", "req"), new ObjectMapper());
        assertThat(invalid.generate("状态", List.of(result())).failureType()).isEqualTo("MODEL_INVALID_STRUCTURE");
    }

    private AssistantToolResult<AssistantToolData.EventContext> result() {
        return new AssistantToolResult<>(AssistantTool.GET_EVENT_CONTEXT, true, 1, "EVT-01J0000000000", null,
                new AssistantToolData.EventContext("EVT-01J0000000000", "标题", "摘要", "ANALYZED", null, null, null,
                        null, null, null, 1, List.of(), null, List.of()));
    }
}
