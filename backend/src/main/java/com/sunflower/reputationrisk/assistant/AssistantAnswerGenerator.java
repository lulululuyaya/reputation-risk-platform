package com.sunflower.reputationrisk.assistant;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGateway;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelGatewayException;
import com.sunflower.reputationrisk.analysis.agent.gateway.ModelRequest;
import com.sunflower.reputationrisk.assistant.api.AssistantToolData;
import com.sunflower.reputationrisk.assistant.api.AssistantToolResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/** Optional model wording only: tool routing and every business fact remain deterministic and read-only. */
@Service
@Profile({"local", "mock-local"})
public class AssistantAnswerGenerator {
    private static final Logger log = LoggerFactory.getLogger(AssistantAnswerGenerator.class);
    private static final String PROMPT_VERSION = "assistant-chat-v2";
    private static final String SYSTEM = """
            你是信用卡舆情助手。只能依据用户问题和提供的结构化只读工具结果组织中文回答。
            区分已确认事实、规则或模型研判、未完成业务步骤和数据缺失；不得编造部门、复核、路由、工单或风险原因。
            面向业务用户使用自然、简洁的中文，不得直接展示英文枚举、内部字段名、规则版本、模型版本、证据代码或思考过程。
            状态、风险等级、平台、来源和流程状态必须转换为中文；风险原因应归纳为最多五条去重后的业务表述。
            ISSUE_*、HIGH、CRITICAL、NEW、MIXED、PRIMARY_CONTENT 等内部代码只能用于理解，不得原样出现在回答中。
            回答“状态”时，要区分事件记录状态与处置进度：若存在处理中工单，应明确处置正在推进，不能称为待处理或未开始。
            最新人工确认的部门路由优先于事件基础字段；路由已人工确认且有主责部门时，不得声称主责部门尚未确定。
            不得建议或声称已经执行任何写操作。只返回 JSON 对象：{"answer":"..."}。
            """;
    private final AssistantProperties properties;
    private final AssistantModelGatewayProvider gatewayProvider;
    private final ObjectMapper json;

    public AssistantAnswerGenerator(AssistantProperties properties, AssistantModelGatewayProvider gatewayProvider, ObjectMapper json) {
        this.properties = properties;
        this.gatewayProvider = gatewayProvider;
        this.json = json;
    }

    public Result generate(String question, List<AssistantToolResult<? extends AssistantToolData>> toolResults) {
        log.info("generate questionNonEmpty={} toolCount={} modelEnabled={}",
                question != null && !question.isBlank(), toolResults.size(), properties.isModelEnabled());
        if (!properties.isModelEnabled()) {
            log.warn("generate model not enabled");
            return Result.notAttempted();
        }
        ModelGateway gateway = gatewayProvider.getIfAvailable();
        if (gateway == null) {
            log.warn("generate gateway unavailable");
            return Result.failed("MODEL_GATEWAY_UNAVAILABLE");
        }
        try {
            String payload = json.writeValueAsString(new Payload(question, toolResults));
            log.info("generate invoking model, payloadLength={}", payload.length());
            String content = gateway.invoke(new ModelRequest(SYSTEM, payload, PROMPT_VERSION, "assistant-" + UUID.randomUUID())).content();
            log.info("generate model returned contentLength={}", content.length());
            JsonNode root = json.readTree(content);
            if (!root.isObject() || !root.path("answer").isTextual()) {
                log.warn("generate invalid JSON structure from model");
                return Result.failed("MODEL_INVALID_STRUCTURE");
            }
            String answer = root.path("answer").asText().trim();
            if (answer.isBlank()) {
                log.warn("generate answer blank");
                return Result.failed("MODEL_INVALID_STRUCTURE");
            }
            if (answer.length() > 8_000) {
                log.warn("generate answer too long, length={}", answer.length());
                return Result.failed("MODEL_INVALID_STRUCTURE");
            }
            if (exposesInternalCodes(answer)) {
                log.warn("generate answer exposes internal codes");
                return Result.failed("MODEL_INVALID_STRUCTURE");
            }
            log.info("generate success, answerLength={}", answer.length());
            return Result.success(answer);
        } catch (ModelGatewayException exception) {
            log.warn("generate ModelGatewayException type={}", exception.failureType());
            return Result.failed("MODEL_" + exception.failureType().name());
        } catch (Exception exception) {
            log.warn("generate unexpected exception", exception);
            return Result.failed("MODEL_UNAVAILABLE");
        }
    }

    private boolean exposesInternalCodes(String answer) {
        return answer.matches("(?s).*\\b(?:ISSUE_[0-9]+|NEW|HIGH|CRITICAL|MIXED|PRIMARY_CONTENT|MODEL_FALLBACK)\\b.*")
                || answer.contains("SEMANTIC_EVIDENCE_") || answer.contains("LESS_THAN_TWO_EVENT_TIME_POINTS")
                || answer.contains("selected LLM_SUCCESS") || answer.contains("event metric input");
    }

    private record Payload(String question, List<AssistantToolResult<? extends AssistantToolData>> toolResults) { }
    public record Result(boolean attempted, String answer, String failureType) {
        static Result notAttempted() { return new Result(false, null, null); }
        static Result success(String answer) { return new Result(true, answer, null); }
        static Result failed(String failureType) { return new Result(true, null, failureType); }
    }
}
