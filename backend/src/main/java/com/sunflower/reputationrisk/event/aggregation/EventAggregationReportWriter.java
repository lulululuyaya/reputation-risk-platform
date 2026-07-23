package com.sunflower.reputationrisk.event.aggregation;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Writes a compact report only after a completed local aggregation execution. */
class EventAggregationReportWriter {
    void write(EventAggregationExecution execution, EventAggregationProperties properties) {
        Path path = resolve();
        try {
            Files.createDirectories(path.getParent());
            String report = "# M3 事件聚合基线报告\n\n"
                    + "- 执行时间：" + LocalDateTime.now() + "\n"
                    + "- 聚合 traceId：`" + execution.traceId() + "`\n"
                    + "- 聚合规则：`" + execution.aggregationKey() + "`\n"
                    + "- Demo 清单：`" + properties.getDemoManifest() + "`\n"
                    + "- analysis_key：`" + properties.getAnalysisKey() + "`\n"
                    + "- dry-run：`" + execution.dryRun() + "`\n\n"
                    + "## 配置\n\n"
                    + "- 时间窗口：" + properties.getTimeWindowHours() + " 小时\n"
                    + "- 文本相似度阈值：" + properties.getTextSimilarityThreshold() + "\n"
                    + "- 高文本相似度阈值：" + properties.getHighTextSimilarityThreshold() + "\n"
                    + "- 要求业务分类匹配：" + properties.isRequireBusinessMatch() + "\n\n"
                    + "- 允许单帖事件：" + properties.isAllowSingletonEvent() + "\n\n"
                    + "- 单帖事件最低风险：" + properties.getSingletonEventMinRiskLevel() + "\n\n"
                    + "## 结果\n\n"
                    + "- 清单输入：" + execution.inputCount() + "\n- 有效 M2 SUCCESS 分析：" + execution.validAnalysisCount()
                    + "\n- 聚合内容：" + execution.aggregatedCount() + "\n- 跳过：" + execution.skippedCount()
                    + "\n- 失败：" + execution.failedCount() + "\n- 事件：" + execution.eventCount()
                    + "\n- 关系：" + execution.relationCount() + "\n- 单帖事件：" + execution.singletonEventCount()
                    + "\n- 最大成员数：" + execution.maxEventSize() + "\n\n"
                    + "## 事件业务分类分布\n\n" + markdownCount(execution.events().stream().collect(Collectors.groupingBy(EventClusterPlan::businessCategory, Collectors.counting())))
                    + "\n## 事件当前风险分布\n\n" + markdownCount(execution.events().stream().collect(Collectors.groupingBy(EventClusterPlan::currentRisk, Collectors.counting())))
                    + "\n## 事件潜在风险分布\n\n" + markdownCount(execution.events().stream().collect(Collectors.groupingBy(EventClusterPlan::potentialRisk, Collectors.counting())))
                    + "\n## 聚合内容平台分布\n\n" + markdownCount(execution.events().stream().flatMap(event -> event.members().stream())
                    .collect(Collectors.groupingBy(EventAggregationContent::platformCode, Collectors.counting())))
                    + "\n## 事件规模分布\n\n" + sizeDistribution(execution.events())
                    + "- 平均成员数：" + averageSize(execution.events()) + "\n- 中位成员数：" + medianSize(execution.events())
                    + "\n- 最大成员数：" + execution.maxEventSize() + "\n"
                    + "\n## 跳过和失败\n\n" + markdownCount(execution.contentResults().stream().filter(item -> !"AGGREGATED".equals(item.status()))
                    .collect(Collectors.groupingBy(item -> item.status() + ":" + item.reasonCode(), Collectors.counting())))
                    + "\n## 代表事件\n\n" + execution.events().stream().sorted(Comparator.comparingInt((EventClusterPlan event) -> event.members().size()).reversed())
                    .limit(5).map(event -> "- `" + event.fingerprint().substring(0, 16) + "`：" + event.eventTitle() + "；分类="
                            + event.businessCategory() + "；风险=" + event.currentRisk() + "/" + event.potentialRisk()
                            + "；成员=" + event.members().stream().map(EventAggregationContent::contentId).sorted().toList()).collect(Collectors.joining("\n"))
                    + "\n\n## 已知限制\n\n- 仅处理当前配置指定的 M2 SUCCESS 内容集合。\n- 默认使用确定性规则与字符 n-gram Jaccard；如启用 M3 第二阶段 Hybrid，可补充 Embedding 特征和 LLM 灰区复核，但外部模型关闭时会自动降级为纯规则。\n- 本报告只描述聚合运行结果，不代表部门路由、工单处理、知识沉淀或前端展示验收。\n"
                    + "- Ground Truth 未被聚合运行时读取；仅可在后续独立评估中使用。\n"
                    + "- 同一 aggregation_key 采用事务内全量原子替换；事件编码和 fingerprint 仅由 aggregation_key 与排序后的成员 content_id 生成。第二次同配置执行后应通过运行审计和稳定 fingerprint 复核幂等性。\n"
                    + "- 后续 M3-B 再引入人工拆分/合并与独立聚合质量评估，不改变本基线的输入边界。\n"
                    + "- V2 业务分诊规则：HIGH/CRITICAL 单条舆情可直接事件化；LOW/MEDIUM 单条舆情先记录为 WATCHING_SINGLETON，只有在窗口内出现相似第二条、传播扩大或指标异常后才升级为事件。\n";
            Files.writeString(path, report, StandardCharsets.UTF_8);
        } catch (IOException exception) { throw new IllegalStateException("cannot write M3 aggregation report", exception); }
    }
    private String markdownCount(Map<String, Long> counts) { return counts.isEmpty() ? "无\n" : counts.entrySet().stream().sorted(Map.Entry.comparingByKey())
            .map(entry -> "- `" + entry.getKey() + "`：" + entry.getValue()).collect(Collectors.joining("\n")) + "\n"; }
    private String sizeDistribution(List<EventClusterPlan> events) {
        return markdownCount(events.stream().collect(Collectors.groupingBy(event -> String.valueOf(event.members().size()), Collectors.counting())));
    }
    private String averageSize(List<EventClusterPlan> events) {
        return events.isEmpty() ? "0.00" : String.format(Locale.ROOT, "%.2f", events.stream().mapToInt(event -> event.members().size()).average().orElse(0));
    }
    private String medianSize(List<EventClusterPlan> events) {
        if (events.isEmpty()) return "0";
        List<Integer> sizes = events.stream().map(event -> event.members().size()).sorted().toList();
        int middle = sizes.size() / 2;
        if (sizes.size() % 2 == 1) return String.valueOf(sizes.get(middle));
        return String.format(Locale.ROOT, "%.1f", (sizes.get(middle - 1) + sizes.get(middle)) / 2.0);
    }
    private Path resolve() { Path direct = Path.of("docs/reports/M3_EVENT_AGGREGATION_BASELINE_REPORT.md"); return Files.exists(direct.getParent()) ? direct : Path.of("../docs/reports/M3_EVENT_AGGREGATION_BASELINE_REPORT.md"); }
}
