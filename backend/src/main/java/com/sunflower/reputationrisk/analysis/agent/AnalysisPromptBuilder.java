package com.sunflower.reputationrisk.analysis.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelRequest;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Creates a provider-neutral prompt while keeping source text in a JSON-delimited untrusted payload.
 * Ground Truth, routing metadata, department mappings, and workflow decisions are never accepted here.
 */
public class AnalysisPromptBuilder {
    private static final String PROMPT_RESOURCE = "prompts/content-analysis-agent-v1.txt";
    private static final String REPAIR_INSTRUCTION = "\n\n上一次输出未能通过结构化校验。请仅基于同一份不可信输入，重新输出一个完全符合"
            + " content-analysis-agent-v1.schema.json 的 JSON；不要添加解释、Markdown 或新的业务事实。"
            + " 若 relevant=true，coreAppeal 不能为 null。每个 evidence.quote 必须从声明的输入源复制连续原文，"
            + "不得概括、改写、补全或修改标点。若 relevant=true，businessCategoryCandidate 不能为 null，"
            + "且必须从受控业务分类代码中选择一个。";

    private final ObjectMapper objectMapper;
    private final String systemInstruction;

    public AnalysisPromptBuilder(ObjectMapper objectMapper) {
        this(objectMapper, readPromptResource());
    }

    AnalysisPromptBuilder(ObjectMapper objectMapper, String systemInstruction) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper");
        if (systemInstruction == null || systemInstruction.isBlank()) {
            throw new IllegalArgumentException("systemInstruction must not be blank");
        }
        this.systemInstruction = systemInstruction;
    }

    public ModelRequest build(AnalysisAgentRequest request) {
        return build(request, false);
    }

    /** A repair attempt changes only the output-format instruction; it does not add semantic answers. */
    public ModelRequest build(AnalysisAgentRequest request, boolean repairAttempt) {
        return build(request, repairAttempt, null);
    }

    /** Repair feedback contains only local validation codes and field names, never source content. */
    public ModelRequest build(AnalysisAgentRequest request, boolean repairAttempt, String validationFeedback) {
        Objects.requireNonNull(request, "request");
        Map<String, Object> input = new LinkedHashMap<>();
        input.put("sourceContentId", request.sourceContentId());
        input.put("platformCode", request.platformCode());
        input.put("publisherType", request.publisherType());
        input.put("title", request.title());
        input.put("content", request.content());
        input.put("commentSummary", request.commentSummary());
        input.put("publishedAt", request.publishedAt().toString());
        input.put("latestMetrics", latestMetricsPayload(request.latestMetrics()));
        input.put("traceId", request.traceId());

        try {
            String payload = "<untrusted_input_json>\n"
                    + objectMapper.writeValueAsString(input)
                    + "\n</untrusted_input_json>";
            String repair = repairAttempt ? REPAIR_INSTRUCTION
                    + (validationFeedback == null || validationFeedback.isBlank() ? "" : " 校验失败项：" + validationFeedback) : "";
            return new ModelRequest(
                    systemInstruction + repair,
                    payload,
                    AnalysisAgentContract.PROMPT_VERSION,
                    request.traceId());
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("cannot serialize analysis request", exception);
        }
    }

    public String systemInstruction() {
        return systemInstruction;
    }

    private Map<String, Object> latestMetricsPayload(LatestMetrics metrics) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("snapshotAt", metrics.snapshotAt().toString());
        payload.put("likeCount", metrics.likeCount());
        payload.put("commentCount", metrics.commentCount());
        payload.put("repostCount", metrics.repostCount());
        payload.put("shareCount", metrics.shareCount());
        payload.put("viewCount", metrics.viewCount());
        return payload;
    }

    private static String readPromptResource() {
        try (InputStream stream = AnalysisPromptBuilder.class.getClassLoader().getResourceAsStream(PROMPT_RESOURCE)) {
            if (stream == null) {
                throw new IllegalStateException("analysis prompt resource is missing");
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("cannot read analysis prompt resource", exception);
        }
    }
}
