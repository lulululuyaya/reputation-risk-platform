package com.sunflower.reputationrisk.analysis.agent.gateway;

import com.sunflower.reputationrisk.analysis.agent.AgentExecutionFailureType;

import java.util.Objects;

/**
 * A safe gateway error. Its message deliberately contains no provider response body, request payload,
 * URL query, or credential.
 */
public class ModelGatewayException extends RuntimeException {
    private final AgentExecutionFailureType failureType;
    private final Integer httpStatus;

    public ModelGatewayException(AgentExecutionFailureType failureType, String message) {
        this(failureType, message, null, null);
    }

    public ModelGatewayException(AgentExecutionFailureType failureType, String message, Integer httpStatus) {
        this(failureType, message, httpStatus, null);
    }

    public ModelGatewayException(AgentExecutionFailureType failureType, String message, Throwable cause) {
        this(failureType, message, null, cause);
    }

    private ModelGatewayException(AgentExecutionFailureType failureType, String message, Integer httpStatus, Throwable cause) {
        super(message, cause);
        this.failureType = Objects.requireNonNull(failureType, "failureType");
        this.httpStatus = httpStatus;
    }

    public AgentExecutionFailureType failureType() {
        return failureType;
    }

    public Integer httpStatus() {
        return httpStatus;
    }
}
