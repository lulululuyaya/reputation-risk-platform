package com.sunflower.reputationrisk.multiagent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class MultiAgentPromptCatalog {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Map<String, Contract> CONTRACTS = Map.of(
            "emotion-analysis-agent-v1", new Contract("emotion-analysis-agent-v1", "emotion-analysis-prompt-v1", "emotion-analysis-schema-v1", "multi-agent/emotion-analysis-prompt-v1.txt", "multi-agent/emotion-analysis-schema-v1.json"),
            "appeal-extraction-agent-v1", new Contract("appeal-extraction-agent-v1", "appeal-extraction-prompt-v1", "appeal-extraction-schema-v1", "multi-agent/appeal-extraction-prompt-v1.txt", "multi-agent/appeal-extraction-schema-v1.json"),
            "risk-identification-agent-v1", new Contract("risk-identification-agent-v1", "risk-identification-prompt-v1", "risk-identification-schema-v1", "multi-agent/risk-identification-prompt-v1.txt", "multi-agent/risk-identification-schema-v1.json"),
            "handling-recommendation-agent-v1", new Contract("handling-recommendation-agent-v1", "handling-recommendation-prompt-v1", "handling-recommendation-schema-v1", "handling-agent/handling-recommendation-prompt-v1.txt", "handling-agent/handling-recommendation-schema-v1.json")
    );
    private static final Map<String, String> PROMPTS = new ConcurrentHashMap<>();
    private static final Map<String, JsonNode> SCHEMAS = new ConcurrentHashMap<>();

    private MultiAgentPromptCatalog() {
    }

    public static Contract contract(String agentKey) {
        Contract contract = CONTRACTS.get(agentKey);
        if (contract == null) throw new IllegalArgumentException("未知Agent契约：" + agentKey);
        return contract;
    }

    public static String systemInstruction(String agentKey) {
        Contract contract = contract(agentKey);
        return PROMPTS.computeIfAbsent(agentKey, ignored -> readText(contract.promptResource()));
    }

    public static JsonNode schema(String agentKey) {
        Contract contract = contract(agentKey);
        return SCHEMAS.computeIfAbsent(agentKey, ignored -> readJson(contract.schemaResource()));
    }

    public static String promptVersion(String agentKey) {
        return contract(agentKey).promptVersion();
    }

    public static String schemaVersion(String agentKey) {
        return contract(agentKey).schemaVersion();
    }

    private static String readText(String resource) {
        try (InputStream input = classLoader().getResourceAsStream(resource)) {
            if (input == null) throw new IllegalStateException("缺少Agent Prompt资源：" + resource);
            String value = new String(input.readAllBytes(), StandardCharsets.UTF_8).trim();
            if (value.isBlank()) throw new IllegalStateException("Agent Prompt为空：" + resource);
            return value;
        } catch (IOException e) {
            throw new IllegalStateException("读取Agent Prompt失败：" + resource, e);
        }
    }

    private static JsonNode readJson(String resource) {
        try (InputStream input = classLoader().getResourceAsStream(resource)) {
            if (input == null) throw new IllegalStateException("缺少Agent Schema资源：" + resource);
            return JSON.readTree(input);
        } catch (IOException e) {
            throw new IllegalStateException("读取Agent Schema失败：" + resource, e);
        }
    }

    private static ClassLoader classLoader() {
        return MultiAgentPromptCatalog.class.getClassLoader();
    }

    public record Contract(String agentKey, String promptVersion, String schemaVersion, String promptResource, String schemaResource) {
    }
}
