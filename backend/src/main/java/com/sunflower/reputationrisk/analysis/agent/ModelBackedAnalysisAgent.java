package com.sunflower.reputationrisk.analysis.agent;

import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGateway;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGatewayException;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelRequest;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelResponse;
import com.sunflower.reputationrisk.analysis.agent.http.AnalysisAgentHttpProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Objects;

/**
 * Orchestrates a provider-neutral model call, strict local parsing, one bounded retry, and safe
 * fallback. It never writes storage or makes a routing/workflow decision.
 */
public class ModelBackedAnalysisAgent implements AnalysisAgent {
    private static final Logger LOGGER = LoggerFactory.getLogger(ModelBackedAnalysisAgent.class);

    private final ModelGateway modelGateway;
    private final AnalysisPromptBuilder promptBuilder;
    private final AnalysisAgentResponseParser responseParser;
    private final AgentOutputValidator validator;
    private final int maxAttempts;

    public ModelBackedAnalysisAgent(
            ModelGateway modelGateway,
            AnalysisPromptBuilder promptBuilder,
            AnalysisAgentResponseParser responseParser,
            AgentOutputValidator validator,
            AnalysisAgentHttpProperties properties
    ) {
        this(modelGateway, promptBuilder, responseParser, validator,
                Objects.requireNonNull(properties, "properties").getMaxAttempts());
    }

    public ModelBackedAnalysisAgent(
            ModelGateway modelGateway,
            AnalysisPromptBuilder promptBuilder,
            AnalysisAgentResponseParser responseParser,
            AgentOutputValidator validator,
            int maxAttempts
    ) {
        this.modelGateway = Objects.requireNonNull(modelGateway, "modelGateway");
        this.promptBuilder = Objects.requireNonNull(promptBuilder, "promptBuilder");
        this.responseParser = Objects.requireNonNull(responseParser, "responseParser");
        this.validator = Objects.requireNonNull(validator, "validator");
        if (maxAttempts < 1 || maxAttempts > 2) {
            throw new IllegalArgumentException("maxAttempts must be between 1 and 2");
        }
        this.maxAttempts = maxAttempts;
    }

    @Override
    public AnalysisAgentResult analyze(AnalysisAgentRequest request) {
        Objects.requireNonNull(request, "request");
        long executionStartedNanos = System.nanoTime();
        AgentExecutionFailure lastFailure = null;
        String lastRawOutput = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            long startedNanos = System.nanoTime();
            ModelResponse response = null;
            try {
                ModelRequest modelRequest = promptBuilder.build(request, attempt > 1,
                        lastFailure == null ? null : lastFailure.message());
                response = modelGateway.invoke(modelRequest);
                lastRawOutput = response.content();
                AnalysisAgentParseResult parsed = responseParser.parse(request, response);
                if (parsed.isSuccess()) {
                    logAttempt(request.traceId(), attempt, startedNanos, "SUCCESS", null,
                            response.modelVersion(), modelRequest.promptVersion());
                    return parsed.result().withProviderModelMetadata(response.modelName(), response.modelVersion())
                            .withExecutionMetadata(lastRawOutput, attempt,
                            (System.nanoTime() - executionStartedNanos) / 1_000_000L);
                }
                lastFailure = parsed.failure();
                LOGGER.info("analysis_agent_rejected traceId={} attempt={} failureType={} detail={}",
                        safeLogValue(request.traceId()), attempt, lastFailure.type(), safeLogValue(lastFailure.message()));
                logAttempt(request.traceId(), attempt, startedNanos, "REJECTED", lastFailure.type(),
                        response.modelVersion(), modelRequest.promptVersion());
                if (!isRetryable(lastFailure.type(), null) || attempt == maxAttempts) {
                    break;
                }
            } catch (ModelGatewayException exception) {
                lastFailure = new AgentExecutionFailure(exception.failureType(), exception.getMessage());
                logAttempt(request.traceId(), attempt, startedNanos, "FAILED", lastFailure.type(),
                        response == null ? null : response.modelVersion(), AnalysisAgentContract.PROMPT_VERSION);
                if (!isRetryable(exception.failureType(), exception.httpStatus()) || attempt == maxAttempts) {
                    break;
                }
            } catch (RuntimeException exception) {
                lastFailure = new AgentExecutionFailure(AgentExecutionFailureType.NETWORK_ERROR,
                        "model invocation failed before a validated response was available");
                logAttempt(request.traceId(), attempt, startedNanos, "FAILED", lastFailure.type(),
                        response == null ? null : response.modelVersion(), AnalysisAgentContract.PROMPT_VERSION);
                if (attempt == maxAttempts) {
                    break;
                }
            }
        }
        AgentExecutionFailure failure = lastFailure == null
                ? new AgentExecutionFailure(AgentExecutionFailureType.FALLBACK_USED, "model invocation did not run")
                : lastFailure;
        logAttempt(request.traceId(), maxAttempts, 0L, "FALLBACK", AgentExecutionFailureType.FALLBACK_USED,
                null, AnalysisAgentContract.PROMPT_VERSION);
        return new FallbackAnalysisAgent(validator, fallbackReason(failure)).analyze(request)
                .withExecutionMetadata(lastRawOutput, maxAttempts,
                        (System.nanoTime() - executionStartedNanos) / 1_000_000L);
    }

    private boolean isRetryable(AgentExecutionFailureType failureType, Integer httpStatus) {
        return switch (failureType) {
            case NETWORK_TIMEOUT, NETWORK_ERROR, EMPTY_RESPONSE, INVALID_JSON, SCHEMA_VALIDATION_FAILED,
                    BUSINESS_VALIDATION_FAILED -> true;
            case MODEL_HTTP_ERROR -> httpStatus != null && httpStatus >= 500 && httpStatus < 600;
            case AGENT_DISABLED, CONFIGURATION_ERROR, RESPONSE_TOO_LARGE, FALLBACK_USED -> false;
        };
    }

    private String fallbackReason(AgentExecutionFailure failure) {
        return "模型调用未产生可校验的结构化结果（" + failure.type() + "），已降级为人工复核。";
    }

    private void logAttempt(
            String traceId,
            int attempt,
            long startedNanos,
            String status,
            AgentExecutionFailureType failureType,
            String modelVersion,
            String promptVersion
    ) {
        long durationMs = startedNanos == 0L ? 0L : (System.nanoTime() - startedNanos) / 1_000_000L;
        LOGGER.info("analysis_agent_call traceId={} attempt={} durationMs={} status={} failureType={} modelVersion={} promptVersion={}",
                safeLogValue(traceId), attempt, durationMs, status, failureType,
                safeLogValue(modelVersion), safeLogValue(promptVersion));
    }

    private String safeLogValue(String value) {
        if (value == null) {
            return "-";
        }
        return value.replaceAll("[\\r\\n\\t]", "_").substring(0, Math.min(value.length(), 128));
    }
}
