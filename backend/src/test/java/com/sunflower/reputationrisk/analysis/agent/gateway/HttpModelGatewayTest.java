package com.sunflower.reputationrisk.analysis.agent.gateway;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.analysis.agent.AgentExecutionFailureType;
import com.sunflower.reputationrisk.analysis.agent.AnalysisAgentResponseParserTest;
import com.sunflower.reputationrisk.analysis.agent.AnalysisPromptBuilder;
import com.sunflower.reputationrisk.analysis.agent.http.AnalysisAgentHttpProperties;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HttpModelGatewayTest {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void postsOpenAiCompatibleRequestAndReadsCredentialOnlyFromResolver() throws Exception {
        AtomicReference<String> method = new AtomicReference<>();
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> authorization = new AtomicReference<>();
        AtomicReference<String> contentType = new AtomicReference<>();
        AtomicReference<String> accept = new AtomicReference<>();
        AtomicReference<String> requestBody = new AtomicReference<>();
        startServer(exchange -> {
            method.set(exchange.getRequestMethod());
            path.set(exchange.getRequestURI().getPath());
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            contentType.set(exchange.getRequestHeaders().getFirst("Content-Type"));
            accept.set(exchange.getRequestHeaders().getFirst("Accept"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            String modelText = AnalysisAgentResponseParserTest.readFixture();
            respond(exchange, 200, objectMapper.writeValueAsString(java.util.Map.of(
                    "id", "local-request-1", "model", "local-model-v1",
                    "choices", java.util.List.of(java.util.Map.of("message", java.util.Map.of("content", modelText))))));
        });
        AtomicReference<String> requestedEnv = new AtomicReference<>();
        HttpModelGateway gateway = gateway(env -> {
            requestedEnv.set(env);
            return "test-only-key";
        });

        ModelResponse response = gateway.invoke(new AnalysisPromptBuilder(objectMapper)
                .build(AnalysisAgentResponseParserTest.sampleRequest()));

        JsonNode body = objectMapper.readTree(requestBody.get());
        assertThat(method.get()).isEqualTo("POST");
        assertThat(path.get()).isEqualTo("/compatible-mode/v1/chat/completions");
        assertThat(contentType.get()).contains("application/json");
        assertThat(accept.get()).contains("application/json");
        assertThat(authorization.get()).isEqualTo("Bearer test-only-key");
        assertThat(requestedEnv.get()).isEqualTo("TEST_MODEL_KEY");
        assertThat(body.path("model").asText()).isEqualTo("local-test-model");
        assertThat(body.path("temperature").asInt()).isZero();
        assertThat(body.path("response_format").path("type").asText()).isEqualTo("json_object");
        assertThat(body.path("messages")).hasSize(2);
        assertThat(body.path("messages").get(1).path("content").asText()).contains("trace-agent-http-001");
        assertThat(response.content()).contains("issueCodeCandidates");
        assertThat(response.providerRequestId()).isEqualTo("local-request-1");
    }

    @Test
    void failuresNeverExposeResolverCredentialAndBoundResponseBodies() throws Exception {
        startServer(exchange -> respond(exchange, 401, "{\"error\":\"bad credential\"}"));
        HttpModelGateway unauthorized = gateway(env -> "test-secret-that-must-not-leak");

        assertThatThrownBy(() -> unauthorized.invoke(new AnalysisPromptBuilder(objectMapper)
                .build(AnalysisAgentResponseParserTest.sampleRequest())))
                .isInstanceOf(ModelGatewayException.class)
                .satisfies(exception -> {
                    ModelGatewayException gatewayException = (ModelGatewayException) exception;
                    assertThat(gatewayException.failureType()).isEqualTo(AgentExecutionFailureType.MODEL_HTTP_ERROR);
                    assertThat(gatewayException.getMessage()).doesNotContain("test-secret-that-must-not-leak");
                });

        server.stop(0);
        startServer(exchange -> respond(exchange, 200, "x".repeat(200)));
        HttpModelGateway tooLarge = gateway(env -> "test-only-key", 20);
        assertThatThrownBy(() -> tooLarge.invoke(new AnalysisPromptBuilder(objectMapper)
                .build(AnalysisAgentResponseParserTest.sampleRequest())))
                .isInstanceOf(ModelGatewayException.class)
                .satisfies(exception -> assertThat(((ModelGatewayException) exception).failureType())
                        .isEqualTo(AgentExecutionFailureType.RESPONSE_TOO_LARGE));
    }

    @Test
    void disabledOrIncompleteConfigurationCannotCreateHttpGateway() {
        AnalysisAgentHttpProperties disabled = new AnalysisAgentHttpProperties();
        assertThat(disabled.isEnabled()).isFalse();

        AnalysisAgentHttpProperties incomplete = new AnalysisAgentHttpProperties();
        incomplete.setEnabled(true);
        assertThatThrownBy(incomplete::validateEnabledConfiguration)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("base-url");
        assertThatThrownBy(() -> incomplete.setMaxAttempts(3))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("between 1 and 2");
    }

    private HttpModelGateway gateway(ModelApiKeyResolver resolver) {
        return gateway(resolver, 1_048_576L);
    }

    private HttpModelGateway gateway(ModelApiKeyResolver resolver, long maxResponseBytes) {
        AnalysisAgentHttpProperties properties = new AnalysisAgentHttpProperties();
        properties.setEnabled(true);
        properties.setBaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/compatible-mode/v1");
        properties.setPath("/chat/completions");
        properties.setModel("local-test-model");
        properties.setConnectTimeout(Duration.ofSeconds(1));
        properties.setReadTimeout(Duration.ofSeconds(2));
        properties.setMaxResponseBytes(maxResponseBytes);
        properties.setApiKeyEnv("TEST_MODEL_KEY");
        return new HttpModelGateway(properties, objectMapper, resolver,
                HttpModelGateway.defaultHttpClient(properties.getConnectTimeout()));
    }

    private void startServer(ExchangeHandler handler) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/compatible-mode/v1/chat/completions", exchange -> {
            try {
                handler.handle(exchange);
            } finally {
                exchange.close();
            }
        });
        server.start();
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    @FunctionalInterface
    private interface ExchangeHandler {
        void handle(HttpExchange exchange) throws IOException;
    }
}
