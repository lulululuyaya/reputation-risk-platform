package com.sunflower.reputationrisk.multiagent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.analysis.agent.gateway.EnvironmentModelApiKeyResolver;
import com.sunflower.reputationrisk.analysis.agent.gateway.HttpModelGateway;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGateway;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelRequest;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelResponse;
import com.sunflower.reputationrisk.analysis.agent.http.AnalysisAgentHttpProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class MultiAgentModelClient {
    private final MultiAgentProperties props;
    private final ObjectMapper json;
    private volatile ModelGateway gateway;

    public MultiAgentModelClient(MultiAgentProperties props, ObjectMapper json) {
        this.props = props;
        this.json = json;
    }

    public boolean available() {
        return text(modelName()) && text(modelBaseUrl()) && text(System.getenv(apiKeyEnv()));
    }

    public ModelResponse invoke(ModelRequest request) {
        if (!available()) {
            throw new IllegalStateException("MULTI_AGENT_MODEL_CONFIGURATION_MISSING");
        }
        if (gateway == null) {
            synchronized (this) {
                if (gateway == null) {
                    AnalysisAgentHttpProperties p = new AnalysisAgentHttpProperties();
                    p.setEnabled(true);
                    p.setBaseUrl(modelBaseUrl());
                    p.setPath(props.getModelPath());
                    p.setModel(modelName());
                    p.setApiKeyEnv(apiKeyEnv());
                    p.setReadTimeout(props.getModelTimeout());
                    p.setConnectTimeout(Duration.ofSeconds(3));
                    p.setTemperature(props.getModelTemperature());
                    p.setMaxOutputTokens(props.getModelMaxOutputTokens());
                    gateway = new HttpModelGateway(p, json, new EnvironmentModelApiKeyResolver(),
                            HttpModelGateway.defaultHttpClient(p.getConnectTimeout()));
                }
            }
        }
        return gateway.invoke(request);
    }

    private String modelName() {
        return first(props.getModelName(), System.getenv("MODEL_NAME"));
    }

    private String modelBaseUrl() {
        return first(props.getModelBaseUrl(), System.getenv("MODEL_BASE_URL"));
    }

    private String apiKeyEnv() {
        String configured = props.getModelApiKeyEnv();
        if (text(configured) && text(System.getenv(configured))) {
            return configured;
        }
        return text(System.getenv("MODEL_API_KEY")) ? "MODEL_API_KEY" : configured;
    }

    private String first(String... values) {
        for (String value : values) {
            if (text(value)) {
                return value;
            }
        }
        return null;
    }

    private boolean text(String value) {
        return value != null && !value.isBlank();
    }
}
