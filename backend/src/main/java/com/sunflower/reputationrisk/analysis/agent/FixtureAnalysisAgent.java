package com.sunflower.reputationrisk.analysis.agent;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Reads a fixed, local JSON result for unit and contract tests. */
public class FixtureAnalysisAgent implements AnalysisAgent {
    private final ObjectMapper objectMapper;
    private final AgentOutputValidator validator;
    private final String fixtureJson;

    public FixtureAnalysisAgent(ObjectMapper objectMapper, AgentOutputValidator validator, InputStream fixture) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
        this.validator = Objects.requireNonNull(validator, "validator");
        this.fixtureJson = readFixture(Objects.requireNonNull(fixture, "fixture"));
    }

    public static FixtureAnalysisAgent fromClasspath(ObjectMapper objectMapper, AgentOutputValidator validator, String resourcePath) {
        InputStream stream = FixtureAnalysisAgent.class.getClassLoader().getResourceAsStream(resourcePath);
        if (stream == null) {
            throw new IllegalArgumentException("fixture resource not found: " + resourcePath);
        }
        return new FixtureAnalysisAgent(objectMapper, validator, stream);
    }

    @Override
    public AnalysisAgentResult analyze(AnalysisAgentRequest request) {
        try {
            AnalysisAgentResult result = objectMapper.readValue(fixtureJson, AnalysisAgentResult.class);
            return validator.validateOrThrow(request, result);
        } catch (IOException exception) {
            throw new UncheckedIOException("cannot parse local analysis fixture", exception);
        }
    }

    private static String readFixture(InputStream fixture) {
        try (fixture) {
            return new String(fixture.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("cannot read local analysis fixture", exception);
        }
    }
}
