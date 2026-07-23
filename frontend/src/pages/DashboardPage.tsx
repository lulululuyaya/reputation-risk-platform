import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import type { EChartsOption } from 'echarts';
import { eventsApi } from '../api/events';
import { fastTrackApi, type AgentOverview, type DemoDashboard, type WorkflowSummary } from '../api/fast-track';
import type { EventQuerySummary, RiskLevelCode } from '../api/contract';
import { LoadError, Loading } from '../components/AsyncState';
import { EChart } from '../components/EChart';
import { RiskTag } from '../components/StatusTag';
import { businessCategoryDisplayLabel, codeLabel, departmentLabel, eventStatusLabel, platformLabel, riskLabel } from '../ui/labels';

type Distribution = Array<{ name: string; value: number }>;

export function DashboardPage() {
  const [data, setData] = useState<DemoDashboard>();
  const [agents, setAgents] = useState<AgentOverview>();
  const [eventItems, setEventItems] = useState<EventQuerySummary[]>([]);
  const [workflows, setWorkflows] = useState<WorkflowSummary[]>([]);
  const [boardError, setBoardError] = useState<string>();
  const [error, setError] = useState<string>();

  const load = useCallback(async () => {
    try {
      const [dashboard, overview] = await Promise.all([fastTrackApi.dashboard(), fastTrackApi.agentOverview()]);
      setData(dashboard);
      setAgents(overview);
      setError(undefined);
      try {
        const [eventPage, workflowItems] = await Promise.all([
          eventsApi.list({ pageNo: 1, pageSize: 100, sortBy: 'lastPublishedAt', sortDirection: 'DESC' }),
          fastTrackApi.workflowSummaries(),
        ]);
        setEventItems(eventPage.items);
        setWorkflows(workflowItems);
        setBoardError(undefined);
      } catch (reason) {
        setEventItems([]);
        setWorkflows([]);
        setBoardError(reason instanceof Error ? reason.message : '舆情看板数据暂不可用');
      }
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '加载失败');
    }
  }, []);

  useEffect(() => { void load(); }, [load]);
  if (error && !data) return <main><LoadError message={error} onRetry={() => void load()} /></main>;
  if (!data) return <main><Loading /></main>;

  const events = data.events;
  const risks = data.risks;
  const works = data.workOrders;
  const knowledge = data.knowledge;
  return <main className="dashboard-page">
    <section className="dashboard-hero"><div><p className="eyebrow">态势总览</p><h1>舆情风险总览</h1><p>实时掌握舆情态势、洞察风险分布，帮助科学决策与高效处置。</p><span className="dashboard-as-of">◷ 本地数据统计 · {new Date(data.asOfAt).toLocaleString('zh-CN')}</span></div><div className="dashboard-hero-art" aria-hidden="true"><span>!</span><i /><i /><i /></div><button className="secondary-button dashboard-refresh" onClick={() => void load()}>↻ 刷新数据</button></section>
    <section className="metric-grid"><Metric kind="events" label="全部事件" value={events.totalEvents} tone="red" /><Metric kind="review" label="待人工复核" value={events.reviewPendingEvents} tone="rose" /><Metric kind="work" label="处理中工单" value={works.processingWorkOrders} tone="amber" /><Metric kind="done" label="已完成工单" value={works.completedWorkOrders} tone="green" /></section>

    <section className="dashboard-shortcuts" aria-label="快捷入口"><div><span className="shortcut-kicker">快速进入</span><strong>今天先处理什么？</strong></div><Link to="/events?status=REVIEW">查看待复核事件 <span>→</span></Link><Link to="/work-orders">进入工单中心 <span>→</span></Link><Link to="/knowledge-search">搜索知识资产 <span>→</span></Link></section>

    <OpinionBoard events={eventItems} workflows={workflows} error={boardError} />

    <section className="two-column"><article className="panel"><h2>风险等级分布</h2><Counts values={[[riskLabel('LOW'), risks.lowRiskEvents], [riskLabel('MEDIUM'), risks.mediumRiskEvents], [riskLabel('HIGH'), risks.highRiskEvents], [riskLabel('CRITICAL'), risks.criticalRiskEvents]]} /></article><article className="panel"><h2>事件工作流状态</h2><Counts values={[[eventStatusLabel('REVIEW'), events.reviewPendingEvents], [eventStatusLabel('ROUTED'), events.routedEvents], [eventStatusLabel('PROCESSING'), events.processingEvents], [eventStatusLabel('OBSERVING'), events.observingEvents], [eventStatusLabel('CLOSED'), events.closedEvents], [eventStatusLabel('REOPENED'), events.reopenedEvents]]} /></article></section>
    <section className="two-column"><article className="panel"><h2>工单状态</h2><Counts values={[["待接单", works.createdWorkOrders], ["已接单", works.acceptedWorkOrders], ["处理中", works.processingWorkOrders], ["已完成", works.completedWorkOrders], ["已驳回", works.rejectedWorkOrders]]} /></article><article className="panel"><h2>知识候选</h2><Counts values={[["全部候选", knowledge.knowledgeCandidateCount], ["待审核", knowledge.pendingReviewKnowledgeCount], ["已发布案例", knowledge.publishedCaseCount], ["已发布标准操作流程", knowledge.publishedSopCount]]} /><p><Link to="/knowledge-candidates">进入知识候选中心 →</Link></p></article></section>
    <section className="two-column"><article className="panel"><h2>多智能体运行中心</h2><p>平均耗时 {agents?.averageLatencyMs ?? 0} 毫秒 · 第 95 百分位 {agents?.p95LatencyMs ?? 0} 毫秒 · 平均置信度 {agents?.averageConfidence ?? 0}</p><Counts values={(agents?.byAgent ?? []).map((item) => [item.displayName, item.totalRuns] as [string, number])} /><p className="muted">运行方式：模型调用 {agents?.modelRuns ?? 0} / 安全模板调用 {agents?.fallbackRuns ?? 0} / 失败 {agents?.failedRuns ?? 0}</p>{(agents?.fallbackRuns ?? 0) > 0 && <p className="muted">安全模板调用表示模型服务未启用、不可用，或模型输出未通过结构化校验；结果只作为工程演示和人工参考。</p>}</article><article className="panel"><h2>最近智能体运行</h2><ul className="code-list">{(agents?.recentRuns ?? []).slice(0, 6).map((item) => <li key={item.agentRunId}><span><Link to={`/events/${item.eventCode}`}>{item.eventTitle}</Link><small>{agentDisplayName(item.agentKey)} · {codeLabel(item.generationMode)} · {item.latencyMs} 毫秒</small></span><strong>{codeLabel(item.status)}</strong></li>)}</ul></article></section>
    <section className="two-column"><article className="panel"><h2>最近负向处置事件</h2><ul className="code-list">{eventItems.slice(0, 5).map((item) => <li key={item.eventId}><span><Link to={`/events/${item.eventId}`}>{item.title}</Link><small>{item.eventCode} · {riskSourceLabel(item.riskAssessmentSource)}</small></span><span><RiskTag level={item.currentRiskLevel} /><small>当前 / <RiskTag level={item.potentialRiskLevel} /> 潜在</small></span></li>)}{!eventItems.length && <li><span className="muted">暂无负向处置事件</span></li>}</ul></article><article className="panel"><h2>最近工单</h2><ul className="code-list">{data.recentWorkOrders.map((item) => <li key={item.public_id}><span><Link to={`/work-orders/${item.public_id}`}>{item.title}</Link><small>{item.public_id}</small></span><strong>{codeLabel(item.status)}</strong></li>)}</ul></article></section>
  </main>;
}

const riskSourceLabel = (source: string) => source === 'FORMAL_M4' ? '事件级风险评估结果' : '聚合风险摘要，待人工复核';

function OpinionBoard({ events, workflows, error }: { events: EventQuerySummary[]; workflows: WorkflowSummary[]; error?: string }) {
  const workflowByEvent = new Map(workflows.map((workflow) => [workflow.eventId, workflow]));
  const currentRisk = distribution(events, (event) => riskLabel(event.currentRiskLevel));
  const potentialRisk = distribution(events, (event) => riskLabel(event.potentialRiskLevel));
  const categories = distribution(events, (event) => event.businessCategoryName ?? businessCategoryDisplayLabel(event.businessCategoryCode));
  const departments = distribution(events, (event) => event.primaryDepartment?.name ?? departmentFromWorkflow(workflowByEvent.get(event.eventId)));
  const platforms = distribution(events.flatMap((event) => event.platforms.map((platform) => ({ platform }))), (item) => platformLabel(item.platform));
  const statuses = distribution(events, (event) => codeLabel(workflowByEvent.get(event.eventId)?.workflowStatus ?? event.status));
  return <section className="panel opinion-board"><div className="section-heading"><div><h2 className="opinion-board-title">舆情看板</h2><p className="opinion-board-subtitle">舆情来源与风险分布</p></div></div>
    {error ? <p className="muted">舆情看板暂不可用：{error}</p> : events.length === 0 ? <p className="muted">当前范围内暂无事件，暂无法生成分布图。</p> : <div className="opinion-board-grid">
      <RiskComparison current={currentRisk} potential={potentialRisk} />
      <PieChart title="来源业务类型" values={categories} emptyHint="业务类型待人工确认" />
      <PieChart title="责任部门" values={departments} emptyHint="尚未完成部门路由" />
      <PieChart title="平台来源" values={platforms} />
      <PieChart title="处置状态" values={statuses} emptyHint="暂未进入处置流程" />
    </div>}
  </section>;
}

function distribution<T>(items: T[], label: (item: T) => string): Distribution {
  const counts = new Map<string, number>();
  items.forEach((item) => counts.set(label(item), (counts.get(label(item)) ?? 0) + 1));
  return [...counts.entries()].map(([name, value]) => ({ name, value })).sort((left, right) => right.value - left.value);
}

function PieChart({ title, values, emptyHint }: { title: string; values: Distribution; emptyHint?: string }) {
  const option: EChartsOption = { tooltip: { trigger: 'item', formatter: '{b}：{c} 起（{d}%）' }, legend: { type: 'scroll', bottom: 0, textStyle: { fontSize: 11 } }, series: [{ type: 'pie', radius: ['38%', '64%'], center: ['50%', '41%'], label: { show: true, formatter: '{b}\n{c}起', fontSize: 10, color: '#4b5563' }, labelLine: { length: 8, length2: 8 }, data: values }] };
  return <article className="opinion-chart"><div className="chart-title-row"><h3>{title}</h3>{values.length <= 1 && <small>{emptyHint ?? '当前范围分类较少'}</small>}</div><EChart option={option} /><DistributionLegend values={values} /></article>;
}

function RiskComparison({ current, potential }: { current: Distribution; potential: Distribution }) {
  const levels: RiskLevelCode[] = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];
  const labels = levels.map(riskLabel);
  const count = (items: Distribution, name: string) => items.find((item) => item.name === name)?.value ?? 0;
  const option: EChartsOption = { tooltip: { trigger: 'axis' }, legend: { bottom: 0, data: ['当前风险', '潜在风险'] }, grid: { left: 34, right: 16, top: 24, bottom: 42 }, xAxis: { type: 'category', data: labels, axisLabel: { fontSize: 11 } }, yAxis: { type: 'value', minInterval: 1 }, series: [{ name: '当前风险', type: 'bar', data: labels.map((label) => count(current, label)), itemStyle: { color: '#c60024' } }, { name: '潜在风险', type: 'bar', data: labels.map((label) => count(potential, label)), itemStyle: { color: '#7ba46c' } }] };
  return <article className="opinion-chart"><h3>当前与潜在风险事件数</h3><EChart option={option} /></article>;
}

type MetricKind = 'events' | 'review' | 'work' | 'done';
function Metric({ kind, label, value, tone }: { kind: MetricKind; label: string; value: number; tone: 'red' | 'rose' | 'amber' | 'green' }) { return <article className={`metric metric-${tone}`}><span className="metric-icon" aria-hidden="true"><MetricIcon kind={kind} /></span><span>{label}</span><strong>{value ?? 0}</strong><small>实时统计</small><i className="metric-accent" /></article>; }
function MetricIcon({ kind }: { kind: MetricKind }) {
  if (kind === 'events') return <svg viewBox="0 0 24 24"><rect x="4" y="4" width="6" height="6" rx="1.5" /><rect x="14" y="4" width="6" height="6" rx="1.5" /><rect x="4" y="14" width="6" height="6" rx="1.5" /><rect x="14" y="14" width="6" height="6" rx="1.5" /></svg>;
  if (kind === 'review') return <svg viewBox="0 0 24 24"><circle cx="12" cy="8" r="3.5" /><path d="M5 20c1.2-4 3.6-6 7-6s5.8 2 7 6" /></svg>;
  if (kind === 'work') return <svg viewBox="0 0 24 24"><path d="M7 4h8l3 3v13H7z" /><path d="M15 4v4h4" /><path d="M10 11h5M10 15h3" /><path d="m14.5 17 1.7 1.7 3.3-4" /></svg>;
  return <svg viewBox="0 0 24 24"><path d="M8 5h8a2 2 0 0 1 2 2v12H6V7a2 2 0 0 1 2-2Z" /><path d="M9 5V3h6v2" /><path d="m9 13 2.2 2.2L16 10.5" /></svg>;
}
function Counts({ values }: { values: Array<[string, number]> }) { return <ul className="code-list">{values.map(([label, count]) => <li key={label}><span>{label}</span><strong>{count ?? 0}</strong></li>)}</ul>; }
function DistributionLegend({ values }: { values: Distribution }) {
  return <ul className="mini-distribution">{values.slice(0, 5).map((item) => <li key={item.name}><span>{item.name}</span><strong>{item.value} 起</strong></li>)}</ul>;
}
function departmentFromWorkflow(workflow: WorkflowSummary | undefined) {
  return workflow?.primaryDepartmentCode ? departmentLabel(workflow.primaryDepartmentCode) : '待人工路由';
}
function agentDisplayName(agentKey: string) {
  if (agentKey.startsWith('emotion')) return '情感研判';
  if (agentKey.startsWith('appeal')) return '诉求提取';
  if (agentKey.startsWith('risk')) return '风险识别';
  return '处置建议';
}
