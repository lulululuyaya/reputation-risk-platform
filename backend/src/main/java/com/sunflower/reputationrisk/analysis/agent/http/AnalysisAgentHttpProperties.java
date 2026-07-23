package com.sunflower.reputationrisk.analysis.agent.http;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;

/** Explicit opt-in settings for the external model adapter. No endpoint, model, or credential is defaulted. */
@ConfigurationProperties(prefix = "analysis.agent.http")
public class AnalysisAgentHttpProperties {
    private boolean enabled = false;
    private String baseUrl;
    private String path;
    private String model;
    private Duration connectTimeout = Duration.ofSeconds(2);
    /** Structured generation can legitimately take tens of seconds for long source content. */
    private Duration readTimeout = Duration.ofSeconds(90);
    private HttpClient.Version httpVersion = HttpClient.Version.HTTP_1_1;
    private boolean thinkingEnabled = false;
    /** Provider generation controls. Defaults preserve the existing M2 deterministic request. */
    private double temperature = 0d;
    private Integer maxOutputTokens;
    private int maxAttempts = 2;
    private long maxResponseBytes = 1_048_576L;
    private String apiKeyEnv = "MODEL_API_KEY";

    public void validateEnabledConfiguration() {
        if (!enabled) {
            return;
        }
        requireText(baseUrl, "analysis.agent.http.base-url");
        requireText(path, "analysis.agent.http.path");
        requireText(model, "analysis.agent.http.model");
        requireText(apiKeyEnv, "analysis.agent.http.api-key-env");
        if (connectTimeout == null || connectTimeout.isNegative() || connectTimeout.isZero()) {
            throw new IllegalStateException("analysis.agent.http.connect-timeout must be positive");
        }
        if (readTimeout == null || readTimeout.isNegative() || readTimeout.isZero()) {
            throw new IllegalStateException("analysis.agent.http.read-timeout must be positive");
        }
        if (maxResponseBytes < 1) {
            throw new IllegalStateException("analysis.agent.http.max-response-bytes must be positive");
        }
        try {
            URI uri = URI.create(baseUrl);
            if (!uri.isAbsolute() || uri.getHost() == null || uri.getUserInfo() != null) {
                throw new IllegalArgumentException("not an absolute host URI");
            }
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("analysis.agent.http.base-url must be an absolute URI without user info");
        }
        if (!path.startsWith("/")) {
            throw new IllegalStateException("analysis.agent.http.path must start with '/'");
        }
    }

    private static void requireText(String value, String property) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(property + " is required when analysis.agent.http.enabled=true");
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public Duration getConnectTimeout() {
        return connectTimeout;
    }

    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public Duration getReadTimeout() {
        return readTimeout;
    }

    public void setReadTimeout(Duration readTimeout) {
        this.readTimeout = readTimeout;
    }

    public HttpClient.Version getHttpVersion() {
        return httpVersion;
    }

    public void setHttpVersion(HttpClient.Version httpVersion) {
        if (httpVersion == null) {
            throw new IllegalArgumentException("analysis.agent.http.http-version is required");
        }
        this.httpVersion = httpVersion;
    }

    public boolean isThinkingEnabled() {
        return thinkingEnabled;
    }

    public void setThinkingEnabled(boolean thinkingEnabled) {
        this.thinkingEnabled = thinkingEnabled;
    }

    public double getTemperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        if (temperature < 0d || temperature > 2d) {
            throw new IllegalArgumentException("analysis.agent.http.temperature must be between 0 and 2");
        }
        this.temperature = temperature;
    }

    public Integer getMaxOutputTokens() {
        return maxOutputTokens;
    }

    public void setMaxOutputTokens(Integer maxOutputTokens) {
        if (maxOutputTokens != null && maxOutputTokens < 1) {
            throw new IllegalArgumentException("analysis.agent.http.max-output-tokens must be positive");
        }
        this.maxOutputTokens = maxOutputTokens;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public void setMaxAttempts(int maxAttempts) {
        if (maxAttempts < 1 || maxAttempts > 2) {
            throw new IllegalArgumentException("analysis.agent.http.max-attempts must be between 1 and 2");
        }
        this.maxAttempts = maxAttempts;
    }

    public long getMaxResponseBytes() {
        return maxResponseBytes;
    }

    public void setMaxResponseBytes(long maxResponseBytes) {
        this.maxResponseBytes = maxResponseBytes;
    }

    public String getApiKeyEnv() {
        return apiKeyEnv;
    }

    public void setApiKeyEnv(String apiKeyEnv) {
        this.apiKeyEnv = apiKeyEnv;
    }
}
