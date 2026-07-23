package com.sunflower.reputationrisk.analysis.agent.gateway;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sunflower.reputationrisk.analysis.agent.AgentExecutionFailureType;
import com.sunflower.reputationrisk.analysis.agent.http.AnalysisAgentHttpProperties;

import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;

/**
 * Opt-in OpenAI-compatible HTTP adapter. The provider envelope is contained here; callers receive
 * only the model text and safe metadata through {@link ModelResponse}.
 */
public class HttpModelGateway implements ModelGateway {
    private final AnalysisAgentHttpProperties properties;
    private final ObjectMapper objectMapper;
    private final ModelApiKeyResolver apiKeyResolver;
    private final HttpClient httpClient;

    public HttpModelGateway(
            AnalysisAgentHttpProperties properties,
            ObjectMapper objectMapper,
            ModelApiKeyResolver apiKeyResolver,
            HttpClient httpClient
    ) {
        this.properties = Objects.requireNonNull(properties, "properties");
        this.properties.validateEnabledConfiguration();
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
        this.apiKeyResolver = Objects.requireNonNull(apiKeyResolver, "apiKeyResolver");
        this.httpClient = Objects.requireNonNull(httpClient, "httpClient");
    }

    @Override
    public ModelResponse invoke(ModelRequest request) {
        Objects.requireNonNull(request, "request");
        String apiKey = resolveApiKey();
        URI endpoint = endpoint();
        String body = requestBody(request);
        HttpRequest httpRequest = HttpRequest.newBuilder(endpoint)
                .timeout(properties.getReadTimeout())
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("User-Agent", "reputation-risk-platform/1.0")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();

        try {
            HttpResponse<InputStream> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofInputStream());
            String responseBody = readBounded(response.body(), properties.getMaxResponseBytes());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ModelGatewayException(AgentExecutionFailureType.MODEL_HTTP_ERROR,
                        "model service returned HTTP status " + response.statusCode(), response.statusCode());
            }
            if (responseBody.isBlank()) {
                throw new ModelGatewayException(AgentExecutionFailureType.EMPTY_RESPONSE,
                        "model service returned an empty HTTP response");
            }
            return extractOpenAiCompatibleResponse(responseBody);
        } catch (HttpTimeoutException exception) {
            throw new ModelGatewayException(AgentExecutionFailureType.NETWORK_TIMEOUT,
                    "model HTTP request timed out", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new ModelGatewayException(AgentExecutionFailureType.NETWORK_ERROR,
                    "model HTTP request was interrupted", exception);
        } catch (IOException exception) {
            throw new ModelGatewayException(AgentExecutionFailureType.NETWORK_ERROR,
                    "model HTTP request failed", exception);
        }
    }

    private String resolveApiKey() {
        String apiKey;
        try {
            apiKey = apiKeyResolver.resolve(properties.getApiKeyEnv());
        } catch (RuntimeException exception) {
            throw new ModelGatewayException(AgentExecutionFailureType.CONFIGURATION_ERROR,
                    "model API credential could not be resolved");
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new ModelGatewayException(AgentExecutionFailureType.CONFIGURATION_ERROR,
                    "model API credential is unavailable");
        }
        return apiKey;
    }

    private URI endpoint() {
        try {
            String baseUrl = properties.getBaseUrl().endsWith("/") ? properties.getBaseUrl() : properties.getBaseUrl() + "/";
            return URI.create(baseUrl).resolve(properties.getPath().substring(1));
        } catch (RuntimeException exception) {
            throw new ModelGatewayException(AgentExecutionFailureType.CONFIGURATION_ERROR,
                    "model endpoint configuration is invalid");
        }
    }

    private String requestBody(ModelRequest request) {
        try {
            ObjectNode root = objectMapper.createObjectNode();
            root.put("model", properties.getModel());
            root.put("temperature", properties.getTemperature());
            if (properties.getMaxOutputTokens() != null) {
                root.put("max_tokens", properties.getMaxOutputTokens());
            }
            root.put("enable_thinking", properties.isThinkingEnabled());
            root.set("response_format", objectMapper.createObjectNode().put("type", "json_object"));
            ArrayNode messages = root.putArray("messages");
            messages.addObject().put("role", "system").put("content", request.systemInstruction());
            messages.addObject().put("role", "user").put("content", request.userPayload());
            return objectMapper.writeValueAsString(root);
        } catch (JsonProcessingException exception) {
            throw new ModelGatewayException(AgentExecutionFailureType.CONFIGURATION_ERROR,
                    "model request could not be serialized");
        }
    }

    private ModelResponse extractOpenAiCompatibleResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            JsonNode choice = root.path("choices").path(0);
            JsonNode content = choice.path("message").path("content");
            if (!content.isTextual() || content.asText().isBlank()) {
                throw new ModelGatewayException(AgentExecutionFailureType.EMPTY_RESPONSE,
                        "model response did not contain choices[0].message.content");
            }
            String modelName = root.path("model").isTextual() ? root.path("model").asText() : properties.getModel();
            String requestId = root.path("id").isTextual() ? root.path("id").asText() : null;
            String modelVersion = root.path("model_version").isTextual() ? root.path("model_version").asText() : modelName;
            return new ModelResponse(content.asText(), modelName, modelVersion, requestId);
        } catch (ModelGatewayException exception) {
            throw exception;
        } catch (JsonProcessingException exception) {
            throw new ModelGatewayException(AgentExecutionFailureType.INVALID_JSON,
                    "model response envelope is not valid JSON");
        }
    }

    private static String readBounded(InputStream input, long maxResponseBytes) throws IOException {
        try (input) {
            byte[] buffer = new byte[8192];
            long total = 0;
            ByteArrayOutputStream content = new ByteArrayOutputStream();
            int count;
            while ((count = input.read(buffer)) >= 0) {
                total += count;
                if (total > maxResponseBytes) {
                    throw new ModelGatewayException(AgentExecutionFailureType.RESPONSE_TOO_LARGE,
                            "model response exceeded configured size limit");
                }
                content.write(buffer, 0, count);
            }
            return content.toString(StandardCharsets.UTF_8);
        }
    }

    public static HttpClient defaultHttpClient(Duration connectTimeout) {
        return defaultHttpClient(connectTimeout, HttpClient.Version.HTTP_1_1);
    }

    /** HTTP/1.1 is the compatibility default; providers can opt into HTTP/2 through configuration. */
    public static HttpClient defaultHttpClient(Duration connectTimeout, HttpClient.Version httpVersion) {
        return HttpClient.newBuilder().connectTimeout(connectTimeout).version(httpVersion).build();
    }
}
