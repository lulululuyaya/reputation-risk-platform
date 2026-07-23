package com.sunflower.reputationrisk.analysis.rule;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.businessfoundation.time.BusinessClock;
import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskLevelConfig;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskRuleSet;
import com.sunflower.reputationrisk.infrastructure.persistence.entity.RiskTriggerRule;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.RiskLevelConfigMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.RiskRuleSetMapper;
import com.sunflower.reputationrisk.infrastructure.persistence.mapper.RiskTriggerRuleMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
@Profile("mock-local")
public class RuleAnalysisService {
    private final JdbcTemplate jdbc; private final ObjectMapper json; private final BusinessClock clock; private final DistributedIdGenerator ids;
    private final RiskRuleSetMapper ruleSets; private final RiskLevelConfigMapper levels; private final RiskTriggerRuleMapper triggers;
    private final RuleContentAnalysisEngine engine = new RuleContentAnalysisEngine();
    public RuleAnalysisService(JdbcTemplate jdbc, ObjectMapper json, BusinessClock clock, DistributedIdGenerator ids, RiskRuleSetMapper ruleSets, RiskLevelConfigMapper levels, RiskTriggerRuleMapper triggers) { this.jdbc=jdbc; this.json=json; this.clock=clock; this.ids=ids; this.ruleSets=ruleSets; this.levels=levels; this.triggers=triggers; }
    public int analyzeBatch(String dataVersion) { return loadContentIds(dataVersion).stream().mapToInt(this::analyzeOne).sum(); }
    public int analyzeOne(long contentId) {
        RiskRuleSet set = Optional.ofNullable(ruleSets.findEffectiveAt(clock.now())).orElseThrow(() -> new IllegalStateException("No published risk rule set"));
        List<RiskLevelConfig> levelConfigs = levels.findByRuleSetId(set.getId()); List<RiskTriggerRule> triggerRules = triggers.findEnabledByRuleSetId(set.getId());
        RuleAnalysisRequest request = loadRequest(contentId); RuleAnalysisResult result = engine.analyze(request, levelConfigs, triggerRules); persist(request, result, set); return 1;
    }
    private List<Long> loadContentIds(String dataVersion) { return jdbc.queryForList("SELECT id FROM raw_public_opinion WHERE is_simulated = 1 AND data_version = ? ORDER BY id", Long.class, dataVersion); }
    private RuleAnalysisRequest loadRequest(long id) {
        Map<String,Object> row = jdbc.queryForMap("SELECT r.id, r.title, r.content_text, p.platform_code, a.publisher_type_code, r.published_at, "
                + "COALESCE((SELECT MAX(m.like_count+m.favorite_count+m.comment_count+m.repost_count+m.share_count) FROM metric_snapshot m WHERE m.content_id=r.id),0) latest_engagement, "
                + "COALESCE((SELECT MAX(m.comment_count) FROM metric_snapshot m WHERE m.content_id=r.id),0) latest_comment_count, "
                + "COALESCE((SELECT COUNT(*) FROM public_opinion_comment c WHERE c.content_id=r.id),0) comment_count, "
                + "COALESCE((SELECT MAX(m2.like_count+m2.favorite_count+m2.comment_count+m2.repost_count+m2.share_count) FROM metric_snapshot m2 WHERE m2.content_id=r.id AND m2.snapshot_at < (SELECT MAX(m3.snapshot_at) FROM metric_snapshot m3 WHERE m3.content_id=r.id)),0) previous_engagement "
                + "FROM raw_public_opinion r JOIN source_platform p ON p.id=r.platform_id LEFT JOIN publisher_account a ON a.id=r.publisher_id WHERE r.id=?", id);
        return new RuleAnalysisRequest(id, (String)row.get("title"), (String)row.get("content_text"), (String)row.get("platform_code"), (String)row.get("publisher_type_code"),
                toLocalDateTime(row.get("published_at")), number(row,"latest_engagement"), number(row,"previous_engagement"), number(row,"latest_comment_count"), number(row,"comment_count"), "",
                jdbc.queryForList("SELECT category_code FROM business_category WHERE enabled=1 ORDER BY display_order", String.class), jdbc.queryForList("SELECT issue_code FROM issue_definition WHERE enabled=1 ORDER BY display_order", String.class));
    }
    private long number(Map<String,Object> row,String key){return ((Number)row.get(key)).longValue();}
    private LocalDateTime toLocalDateTime(Object value) { return value instanceof LocalDateTime time ? time : ((java.sql.Timestamp) value).toLocalDateTime(); }
    private void persist(RuleAnalysisRequest request, RuleAnalysisResult result, RiskRuleSet set) {
        Map<String,Object> payload = new LinkedHashMap<>(); payload.put("analysisVersion", RuleAnalysisVersion.KEY); payload.put("evidence", result.evidence()); payload.put("signals", result.signals()); payload.put("currentRiskScore", result.currentRiskScore()); payload.put("potentialRiskScore", result.potentialRiskScore());
        String resultJson; try { resultJson=json.writeValueAsString(payload); } catch(JsonProcessingException exception) { throw new IllegalStateException("Unable to serialize rule evidence", exception); }
        String manualReason = result.manualReviewRequired() ? "规则无法确认 issueCode、无关内容或当前风险较高" : null;
        long id = ids.nextId();
        jdbc.update("INSERT INTO content_analysis (id, public_id, content_id, analysis_version, analysis_key, relevance_code, content_category_code, sentiment_code, business_topic_code, business_category_code, issue_code, risk_level_code, potential_risk_level_code, current_risk_score, potential_risk_score, risk_type_code, is_complaint, involves_regulation, is_media_report, is_official_response, need_manual_review, manual_review_reason, confidence, analysis_source_code, label_version, rule_set_code, rule_set_version, rule_source, result_json, analyzed_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'RULE', ?, ?, ?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE relevance_code=VALUES(relevance_code), content_category_code=VALUES(content_category_code), sentiment_code=VALUES(sentiment_code), business_topic_code=VALUES(business_topic_code), business_category_code=VALUES(business_category_code), issue_code=VALUES(issue_code), risk_level_code=VALUES(risk_level_code), potential_risk_level_code=VALUES(potential_risk_level_code), current_risk_score=VALUES(current_risk_score), potential_risk_score=VALUES(potential_risk_score), risk_type_code=VALUES(risk_type_code), is_complaint=VALUES(is_complaint), involves_regulation=VALUES(involves_regulation), is_media_report=VALUES(is_media_report), is_official_response=VALUES(is_official_response), need_manual_review=VALUES(need_manual_review), manual_review_reason=VALUES(manual_review_reason), confidence=VALUES(confidence), rule_set_code=VALUES(rule_set_code), rule_set_version=VALUES(rule_set_version), rule_source=VALUES(rule_source), result_json=VALUES(result_json), analyzed_at=VALUES(analyzed_at)",
                id, PublicIdCodec.encode("ANL", null, id), request.contentId(), RuleAnalysisVersion.SEQUENCE, RuleAnalysisVersion.KEY, result.relevant()?"RELEVANT":"IRRELEVANT", result.contentType(), result.sentiment(), result.businessCategoryCode()==null?"UNCLASSIFIED":result.businessCategoryCode(), result.businessCategoryCode(), result.issueCode(), result.currentRiskLevel(), result.potentialRiskLevel(), result.currentRiskScore(), result.potentialRiskScore(), null, "COMPLAINT_RECORD".equals(result.contentType()), result.signals().get("regulatoryRisk"), result.signals().get("mediaInvolved"), "OFFICIAL_RESPONSE".equals(result.contentType()), result.manualReviewRequired(), manualReason, result.confidence(), RuleAnalysisVersion.KEY, set.getRuleSetCode(), set.getVersionNo(), set.getRuleSource(), resultJson, clock.now());
    }
}
