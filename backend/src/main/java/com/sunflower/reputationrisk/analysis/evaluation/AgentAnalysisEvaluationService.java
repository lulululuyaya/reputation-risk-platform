package com.sunflower.reputationrisk.analysis.evaluation;

import com.sunflower.reputationrisk.analysis.integration.AgentAnalysisVersion;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Offline-only evaluation. Production analysis does not depend on this class;
 * this is the sole M2 component that joins mock_ground_truth after persistence.
 */
@Service
@Profile("mock-local")
public class AgentAnalysisEvaluationService {
    private static final String RULE_ANALYSIS_KEY = "rule-analysis-v1";
    private final JdbcTemplate jdbc;

    public AgentAnalysisEvaluationService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public AgentEvaluationResult evaluate(String dataVersion, Path output) {
        CompletenessAudit audit = verifyCompleteness(dataVersion);
        List<Map<String, Object>> llm = loadRows(AgentAnalysisVersion.KEY, dataVersion);
        List<Map<String, Object>> rule = audit.ruleAnalysisCount() == audit.contentCount() ? loadRows(RULE_ANALYSIS_KEY, dataVersion) : List.of();
        Map<String, ClassificationMetrics> llmMetrics = metrics(llm);
        Map<String, ClassificationMetrics> ruleMetrics = rule.isEmpty() ? Map.of() : metrics(rule);
        ExecutionAudit execution = executionAudit(llm);
        AgentEvaluationResult result = new AgentEvaluationResult(dataVersion, audit, llmMetrics, ruleMetrics, execution,
                highRisk(llm, "predicted_current", "actual_current"), highRisk(llm, "predicted_potential", "actual_potential"),
                groupedRelevance(llm));
        write(output, result);
        return result;
    }

    private List<Map<String, Object>> loadRows(String analysisKey, String dataVersion) {
        return jdbc.queryForList("SELECT a.relevance_code AS predicted_relevance, a.sentiment_code AS predicted_sentiment, "
                + "a.content_category_code AS predicted_type, a.business_category_code AS predicted_category, "
                + "a.risk_level_code AS predicted_current, a.potential_risk_level_code AS predicted_potential, "
                + "a.issue_code AS predicted_issue, a.model_name, a.analysis_status, a.analysis_source_code, a.duration_ms, "
                + "a.result_json IS NULL AS result_json_missing, g.is_relevant AS actual_relevance, g.sentiment_code AS actual_sentiment, "
                + "g.content_type_code AS actual_type, g.business_topic_code AS actual_category, g.issue_code AS actual_issue, "
                + "g.current_risk_level AS actual_current, g.potential_risk_level AS actual_potential "
                + "FROM content_analysis a JOIN mock_ground_truth g ON g.opinion_id=a.content_id AND g.data_version=? "
                + "JOIN raw_public_opinion r ON r.id=a.content_id AND r.is_simulated=1 AND r.data_version=? WHERE a.analysis_key=?",
                dataVersion, dataVersion, analysisKey);
    }

    private CompletenessAudit verifyCompleteness(String dataVersion) {
        long contents = count("SELECT COUNT(*) FROM raw_public_opinion WHERE is_simulated=1 AND data_version=?", dataVersion);
        long truth = count("SELECT COUNT(*) FROM mock_ground_truth g JOIN raw_public_opinion r ON r.id=g.opinion_id WHERE g.data_version=? AND r.data_version=?", dataVersion, dataVersion);
        long llm = analysisCount(AgentAnalysisVersion.KEY, dataVersion);
        long rule = analysisCount(RULE_ANALYSIS_KEY, dataVersion);
        if (contents == 0 || contents != truth || contents != llm) throw new IllegalStateException("LLM evaluation requires aligned V2 content, ground truth and LLM rows: content=" + contents + ", groundTruth=" + truth + ", llm=" + llm);
        return new CompletenessAudit(contents, truth, llm, rule);
    }

    private long analysisCount(String key, String version) { return count("SELECT COUNT(*) FROM content_analysis a JOIN raw_public_opinion r ON r.id=a.content_id WHERE a.analysis_key=? AND r.is_simulated=1 AND r.data_version=?", key, version); }
    private long count(String sql, Object... values) { Long result = jdbc.queryForObject(sql, Long.class, values); if (result == null) throw new IllegalStateException("count query returned null"); return result; }

    private Map<String, ClassificationMetrics> metrics(List<Map<String, Object>> rows) {
        Map<String, ClassificationMetrics> result = new LinkedHashMap<>();
        result.put("relevance", classify(rows, "predicted_relevance", "actual_relevance", true));
        result.put("sentiment", classify(rows, "predicted_sentiment", "actual_sentiment", false));
        result.put("contentType", classify(rows, "predicted_type", "actual_type", false));
        result.put("businessCategory", classify(rows, "predicted_category", "actual_category", false));
        result.put("issueCode", classify(rows, "predicted_issue", "actual_issue", false));
        result.put("currentRisk", classify(rows, "predicted_current", "actual_current", false));
        result.put("potentialRisk", classify(rows, "predicted_potential", "actual_potential", false));
        return result;
    }

    private ClassificationMetrics classify(List<Map<String, Object>> rows, String predicted, String actual, boolean relevance) {
        Map<String, Long> support = new TreeMap<>(); Map<String, Long> confusion = new TreeMap<>(); TreeSet<String> labels = new TreeSet<>(); long correct = 0;
        for (Map<String, Object> row : rows) { String p=label(row.get(predicted), relevance, predicted), a=label(row.get(actual), relevance, actual); labels.add(p); labels.add(a); support.merge(a,1L,Long::sum); confusion.merge(a+" -> "+p,1L,Long::sum); if (a.equals(p)) correct++; }
        double macroP=0,macroR=0,macroF=0,weightedF=0;
        for (String label : labels) { long tp=0,fp=0,fn=0; for (Map<String,Object> row:rows) { String p=label(row.get(predicted),relevance,predicted), a=label(row.get(actual),relevance,actual); if (label.equals(p)&&label.equals(a)) tp++; else if(label.equals(p)) fp++; else if(label.equals(a)) fn++; }
            double p=ratio(tp,tp+fp), r=ratio(tp,tp+fn), f=f1(p,r); macroP+=p;macroR+=r;macroF+=f;weightedF+=f*support.getOrDefault(label,0L); }
        int size=labels.size(); return new ClassificationMetrics(round(ratio(correct,rows.size())),round(macroP/size),round(macroR/size),round(macroF/size),round(weightedF/rows.size()),Map.copyOf(support),Map.copyOf(confusion));
    }

    private ExecutionAudit executionAudit(List<Map<String,Object>> rows) {
        Map<String,Long> statuses=new TreeMap<>(), sources=new TreeMap<>(), models=new TreeMap<>(); List<Long> durations=new ArrayList<>(); long issue=0,jsonMissing=0;
        for (Map<String,Object> row:rows) { String status=label(row.get("analysis_status"),false,"analysis_status"); statuses.merge(status,1L,Long::sum); sources.merge(label(row.get("analysis_source_code"),false,"analysis_source_code"),1L,Long::sum); models.merge(label(row.get("model_name"),false,"model_name"),1L,Long::sum); if (!"UNCLASSIFIED".equals(label(row.get("predicted_issue"),false,"predicted_issue"))) issue++; if (Boolean.TRUE.equals(row.get("result_json_missing"))) jsonMissing++; Object duration=row.get("duration_ms"); if(duration instanceof Number n) durations.add(n.longValue()); }
        durations.sort(Comparator.naturalOrder()); long total=rows.size(); long success=statuses.getOrDefault("SUCCESS",0L); long fallback=statuses.getOrDefault("FALLBACK",0L); long failed=statuses.getOrDefault("FAILED",0L); long sum=durations.stream().mapToLong(Long::longValue).sum(); long p95=durations.isEmpty()?0:durations.get(Math.max(0,(int)Math.ceil(durations.size()*.95)-1));
        return new ExecutionAudit(Map.copyOf(statuses),Map.copyOf(sources),Map.copyOf(models),round(ratio(success,total)),round(ratio(fallback,total)),round(ratio(failed,total)),round(ratio(issue,total)),round(ratio(jsonMissing,total)),round(ratio(sum,total)),p95);
    }

    private HighRiskAudit highRisk(List<Map<String,Object>> rows,String predicted,String actual) { long actualHigh=0,predictedHigh=0,hit=0,severeMiss=0; for(Map<String,Object> row:rows){boolean a=high(label(row.get(actual),false,actual)),p=high(label(row.get(predicted),false,predicted)); if(a){actualHigh++;if(p)hit++;else severeMiss++;} if(p)predictedHigh++;} return new HighRiskAudit(actualHigh,predictedHigh,hit,severeMiss,round(ratio(hit,actualHigh)),round(ratio(severeMiss,actualHigh))); }
    private Map<String,ClassificationMetrics> groupedRelevance(List<Map<String,Object>> rows) { Map<String,List<Map<String,Object>>> grouped=new TreeMap<>(); for(Map<String,Object> row:rows) grouped.computeIfAbsent(label(row.get("analysis_status"),false,"analysis_status"), ignored->new ArrayList<>()).add(row); Map<String,ClassificationMetrics> out=new TreeMap<>(); grouped.forEach((status,values)->out.put(status,classify(values,"predicted_relevance","actual_relevance",true))); return Map.copyOf(out); }
    private boolean high(String value){return "HIGH".equals(value)||"CRITICAL".equals(value);}
    private String label(Object value,boolean relevance,String column){if(relevance)return RelevanceConfusionMatrix.decode(value,column)?"RELEVANT":"IRRELEVANT";return value==null?"UNCLASSIFIED":String.valueOf(value);}
    private double ratio(long numerator,long denominator){return denominator==0?0:(double)numerator/denominator;}
    private double f1(double p,double r){return p+r==0?0:2*p*r/(p+r);}
    private double round(double value){return Math.round(value*10000d)/10000d;}

    private void write(Path path, AgentEvaluationResult result) {
        try { Files.createDirectories(path.getParent()); StringBuilder out=new StringBuilder("# M2 V2 LLM 内容分析离线评估报告\n\n"); out.append("- 数据版本：").append(result.dataVersion()).append("\n- analysis_key：").append(AgentAnalysisVersion.KEY).append("\n- 样本数：").append(result.audit().contentCount()).append("\n- Ground Truth 仅在本离线模块读取；未参与生产分析。\n\n## 执行审计\n\n"); ExecutionAudit e=result.execution(); out.append("- 状态分布：").append(e.statuses()).append("\n- 来源分布：").append(e.sources()).append("\n- 模型分布：").append(e.models()).append("\n- 模型 SUCCESS 覆盖率：").append(e.modelSuccessCoverage()).append("\n- fallback 率：").append(e.fallbackRate()).append("\n- FAILED 率：").append(e.failedRate()).append("\n- issueCode 覆盖率：").append(e.issueCoverage()).append("\n- 未解析率（result_json 缺失）：").append(e.unparsedRate()).append("\n- 平均耗时（ms）：").append(e.averageDurationMs()).append("\n- P95 耗时（ms）：").append(e.p95DurationMs()).append("\n\n");
            out.append("## LLM 分类指标\n\n"); result.llmMetrics().forEach((name,m)->appendMetrics(out,name,m)); out.append("## 高风险审计\n\n"); appendHighRisk(out,"当前风险",result.currentHighRisk()); appendHighRisk(out,"潜在风险",result.potentialHighRisk()); out.append("\n## 按执行状态的相关性表现\n\n"); result.groupedRelevance().forEach((status,m)->out.append("- ").append(status).append("：accuracy=").append(m.accuracy()).append("，macroF1=").append(m.macroF1()).append("，support=").append(m.support()).append("\n")); if(!result.ruleMetrics().isEmpty()){out.append("\n## Rule 基线对比（Macro-F1）\n\n"); result.ruleMetrics().forEach((name,m)->out.append("- ").append(name).append("：").append(m.macroF1()).append("\n"));} out.append("\n## 结论限制\n\n本报告评估持久化结果，不会以 Ground Truth 修正模型输出。Provider fallback 应与模型 SUCCESS 分组解读，不能伪装成真实模型成功结果。\n"); Files.writeString(path,out.toString()); } catch(IOException exception){throw new IllegalStateException("Unable to write Agent evaluation report",exception);}
    }
    private void appendMetrics(StringBuilder out,String name,ClassificationMetrics m){out.append("### ").append(name).append("\n\n"); if("issueCode".equals(name)&&m.support().size()==1&&m.support().containsKey("UNCLASSIFIED")){out.append("- Accuracy / Macro 指标：不适用（V2 Ground Truth 没有已标注 issueCode，不能把空值对空值计为准确）。\n");}else{out.append("- Accuracy：").append(m.accuracy()).append("\n- Macro Precision：").append(m.macroPrecision()).append("\n- Macro Recall：").append(m.macroRecall()).append("\n- Macro-F1：").append(m.macroF1()).append("\n- Weighted-F1：").append(m.weightedF1()).append("\n");}out.append("- support：").append(m.support()).append("\n- 混淆矩阵（actual -> predicted）：").append(m.confusion()).append("\n\n");}
    private void appendHighRisk(StringBuilder out,String name,HighRiskAudit h){out.append("### ").append(name).append("\n\n- 实际 HIGH/CRITICAL：").append(h.actualHigh()).append("\n- 预测 HIGH/CRITICAL：").append(h.predictedHigh()).append("\n- High-risk Recall：").append(h.recall()).append("\n- severe miss：").append(h.severeMissCount()).append("\n- severe miss rate：").append(h.severeMissRate()).append("\n\n");}

    public record CompletenessAudit(long contentCount,long groundTruthCount,long llmAnalysisCount,long ruleAnalysisCount) {}
    public record ClassificationMetrics(double accuracy,double macroPrecision,double macroRecall,double macroF1,double weightedF1,Map<String,Long> support,Map<String,Long> confusion) {}
    public record ExecutionAudit(Map<String,Long> statuses,Map<String,Long> sources,Map<String,Long> models,double modelSuccessCoverage,double fallbackRate,double failedRate,double issueCoverage,double unparsedRate,double averageDurationMs,long p95DurationMs) {}
    public record HighRiskAudit(long actualHigh,long predictedHigh,long hits,long severeMissCount,double recall,double severeMissRate) {}
    public record AgentEvaluationResult(String dataVersion,CompletenessAudit audit,Map<String,ClassificationMetrics> llmMetrics,Map<String,ClassificationMetrics> ruleMetrics,ExecutionAudit execution,HighRiskAudit currentHighRisk,HighRiskAudit potentialHighRisk,Map<String,ClassificationMetrics> groupedRelevance) {}
}
