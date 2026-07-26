import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import type { EChartsOption } from 'echarts';
import { fastTrackApi, type ManagementDashboardOverview } from '../api/fast-track';
import type { RiskLevelCode, SlaStatusCode, WorkOrderStatusCode } from '../api/contract';
import { LoadError, Loading } from '../components/AsyncState';
import { EChart } from '../components/EChart';
import { RiskTag, SlaStatusTag, WorkOrderStatusTag } from '../components/StatusTag';
import { businessCategoryDisplayLabel, codeLabel, dataScopeLabel, departmentLabel, eventStatusLabel, platformLabel, riskLabel, workOrderStatusLabel } from '../ui/labels';

type Distribution = Array<{ name: string; value: number }>;

export function DashboardPage() {
  const [data, setData] = useState<ManagementDashboardOverview>();
  const [boardError, setBoardError] = useState<string>();
  const [error, setError] = useState<string>();

  const load = useCallback(async () => {
    try {
      const dashboard = await fastTrackApi.managementDashboard();
      setData(dashboard);
      setError(undefined);
      setBoardError(undefined);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '加载失败');
    }
  }, []);

  useEffect(() => { void load(); }, [load]);
  if (error && !data) return <main><LoadError message={error} onRetry={() => void load()} /></main>;
  if (!data) return <main><Loading /></main>;

  const metrics = data.metrics;
  return <main className="dashboard-page">
    <section className="dashboard-hero"><div><h1>舆情态势总览</h1><span className="dashboard-as-of">{dataScopeLabel(data.scope.scopeCode)} · 截止 {new Date(data.generatedAt).toLocaleString('zh-CN')}</span></div><div className="dashboard-hero-art" aria-hidden="true"><span>!</span><i /><i /><i /></div><button className="secondary-button dashboard-refresh" onClick={() => void load()}>更新态势数据</button></section>
    <section className="metric-grid"><Metric to="/events?currentRiskLevel=CRITICAL" label="重大风险事件" value={metrics.criticalEvents} hint="当前风险为重大" tone="current" /><Metric to="/events?potentialRiskLevel=CRITICAL" label="潜在重大风险" value={metrics.potentialCriticalEvents} hint="潜在风险为重大" tone="potential" /><Metric to="/events?status=REVIEW" label="待人工复核" value={metrics.pendingReviewEvents} hint="进入待复核事件" tone="alert" /><Metric to="/work-orders" label="已超时工单" value={metrics.overdueWorkOrders} hint="正式 SLA 状态" tone="work" /></section>
    <section className="dashboard-scale-summary"><strong>总体规模</strong><Link to="/events">全部事件 {metrics.totalEvents}</Link><span aria-hidden="true">｜</span><Link to="/work-orders?statusCode=IN_PROGRESS">处理中工单 {metrics.processingWorkOrders}</Link><span aria-hidden="true">｜</span><Link to="/work-orders?statusCode=COMPLETED">已完成工单 {metrics.completedWorkOrders}</Link></section>

    <OpinionBoard chartData={data.chartData} asOfAt={data.generatedAt} error={boardError} />

    <section className="two-column"><WorkflowPanel attention={data.workflowAttention} /><WorkOrderSupervisionPanel supervision={data.workOrderSupervision} /></section>
    <section className="two-column"><PriorityEvents events={data.priorityEvents} /><SupervisionWorkOrders workOrders={data.supervisionWorkOrders} /></section>
    <RiskTrend points={data.riskTrend24h} /><DepartmentPerformance rows={data.departmentPerformance} />
  </main>;
}

const riskSourceLabel = (source: string) => source === 'FORMAL_M4' ? '事件级风险评估结果' : '聚合风险摘要，待人工复核';

function OpinionBoard({ chartData, asOfAt, error }: { chartData: ManagementDashboardOverview['chartData']; asOfAt: string; error?: string }) {
  const currentRisk = labelDistribution(chartData.currentRisk, (value) => riskLabel(value as RiskLevelCode));
  const potentialRisk = labelDistribution(chartData.potentialRisk, (value) => riskLabel(value as RiskLevelCode));
  const categories = labelDistribution(chartData.businessCategory, (value) => businessCategoryDisplayLabel(value));
  const departments = labelDistribution(chartData.department, (value) => departmentLabel(value));
  const platforms = labelDistribution(chartData.platform, (value) => platformLabel(value as never));
  const statuses = labelDistribution(chartData.workflowStatus, (value) => codeLabel(value));
  return <section className="panel opinion-board"><div className="section-heading"><div><h2 className="opinion-board-title">舆情看板</h2><p className="opinion-board-subtitle">全局风险结构</p><p className="panel-hint">统计范围：当前账号可见事件 · 截止时间：{new Date(asOfAt).toLocaleString('zh-CN')} · 风险等级同时保留文字标签。</p></div></div>
    {error ? <p className="muted">舆情看板暂不可用：{error}</p> : <div className="opinion-board-grid">
      <RiskComparison current={currentRisk} potential={potentialRisk} />
      <PieChart title="来源业务类型" values={categories} emptyHint="业务类型待人工确认" />
      <PieChart title="责任部门" values={departments} emptyHint="尚未完成部门路由" />
      <PieChart title="平台来源" values={platforms} />
      <PieChart title="处置状态" values={statuses} emptyHint="暂未进入处置流程" />
    </div>}
  </section>;
}

function labelDistribution(items: Distribution, label: (value: string) => string): Distribution { return items.map((item) => ({ name: label(item.name), value: item.value })); }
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

function Metric({ to, label, value, hint, tone }: { to: string; label: string; value: number; hint: string; tone: 'current' | 'potential' | 'alert' | 'work' }) { return <Link to={to} className={`metric metric-${tone}`}><span>{label}</span><strong>{value ?? 0}</strong><small>{hint} →</small></Link>; }
function WorkflowPanel({ attention }: { attention: ManagementDashboardOverview['workflowAttention'] }) {
  const items = [
    ['REOPENED', attention.reopened, '/events?status=REOPENED'],
    ['REVIEW', attention.pendingReview, '/events?status=REVIEW'],
    ['ROUTING_PENDING', attention.pendingRoutingConfirmation, '/events?status=REVIEW'],
    ['OBSERVING', attention.observing, '/events?status=OBSERVING'],
  ] as const;
  const labels: Record<string, string> = { REOPENED: eventStatusLabel('REOPENED'), REVIEW: eventStatusLabel('REVIEW'), ROUTING_PENDING: '待确认部门路由', OBSERVING: eventStatusLabel('OBSERVING'), PROCESSING: '处理中待跟进' };
  return <article className="panel"><h2>待办与异常流程</h2><p className="panel-hint">按管理优先级展示需要确认或持续跟进的流程。</p><ul className="code-list">{items.filter(([, count]) => count > 0).slice(0, 5).map(([code, count, to]) => <li key={code}><Link to={to}>{labels[code]}</Link><strong>{count}</strong></li>)}{items.every(([, count]) => count === 0) && <li><span className="muted">暂无待办或异常流程</span></li>}</ul></article>;
}
function WorkOrderSupervisionPanel({ supervision }: { supervision: ManagementDashboardOverview['workOrderSupervision'] }) {
  const items = [
    ['OVERDUE', supervision.overdue, '/work-orders'],
    ['CRITICAL_ASSIGNED', supervision.criticalUnassigned, '/work-orders?statusCode=ASSIGNED&priority=CRITICAL'],
    ['REJECTED', supervision.rejected, '/work-orders?statusCode=REJECTED'],
    ['REROUTED', supervision.rerouted, '/work-orders?statusCode=REROUTED'],
  ] as const;
  const labels: Record<string, string> = { OVERDUE: '已超时', CRITICAL_ASSIGNED: '重大风险待接单', REJECTED: '被驳回', REROUTED: '已重新路由' };
  return <article className="panel"><h2>工单督办情况</h2><p className="panel-hint">仅展示当前接口能够准确识别的督办项；暂不推断 SLA 时效。</p><ul className="code-list">{items.filter(([, count]) => count > 0).map(([code, count, to]) => <li key={code}><Link to={to}>{labels[code]}</Link><strong>{count}</strong></li>)}{items.every(([, count]) => count === 0) && <li><span className="muted">暂无可识别的督办异常</span></li>}</ul></article>;
}
function PriorityEvents({ events }: { events: Array<Record<string, unknown>> }) { return <article className="panel"><h2>重点风险事件</h2><ul className="code-list">{events.map((event) => <li key={String(event.eventPublicId)}><span><Link to={`/events/${event.eventPublicId}`}>{String(event.title)}</Link><small>{codeLabel(String(event.workflowStatus ?? ''))} · {codeLabel(String(event.nextAction ?? ''))}</small></span><RiskTag level={event.currentRiskLevel as RiskLevelCode} /></li>)}{!events.length && <li><span className="muted">暂无重点风险事件</span></li>}</ul></article>; }
function SupervisionWorkOrders({ workOrders }: { workOrders: Array<Record<string, unknown>> }) { return <article className="panel"><h2>待督办工单</h2><ul className="code-list">{workOrders.map((workOrder) => { const status = workOrder.statusCode as WorkOrderStatusCode; const slaStatus = workOrder.slaStatusCode as SlaStatusCode; return <li key={String(workOrder.workOrderPublicId)}><span><Link to={`/work-orders/${workOrder.workOrderPublicId}`}>{String(workOrder.title)}</Link><small><WorkOrderStatusTag status={status} /> · {departmentLabel(String(workOrder.department ?? ''))}</small></span><SlaStatusTag status={slaStatus} /></li>; })}{!workOrders.length && <li><span className="muted">暂无待督办工单</span></li>}</ul></article>; }
function RiskTrend({ points }: { points: ManagementDashboardOverview['riskTrend24h'] }) { const labels = points.map((point) => new Date(point.bucketStart).toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })); const option: EChartsOption = { tooltip: { trigger: 'axis' }, legend: { data: ['高风险', '重大风险', '潜在重大风险'] }, xAxis: { type: 'category', data: labels }, yAxis: { type: 'value', minInterval: 1 }, series: [{ name: '高风险', type: 'line', smooth: true, data: points.map((point) => point.highRiskCount) }, { name: '重大风险', type: 'line', smooth: true, data: points.map((point) => point.criticalRiskCount) }, { name: '潜在重大风险', type: 'line', smooth: true, data: points.map((point) => point.potentialCriticalCount) }] }; return <section className="panel"><h2>24 小时风险趋势</h2><EChart option={option} /></section>; }
function DepartmentPerformance({ rows }: { rows: ManagementDashboardOverview['departmentPerformance'] }) { return <section className="panel"><h2>部门处置概览</h2><div className="table-panel"><table><thead><tr><th>部门</th><th>重大风险事件</th><th>待处理工单</th><th>已完成</th><th>已超时</th></tr></thead><tbody>{rows.map((row) => <tr key={row.departmentCode}><td>{departmentLabel(row.departmentCode)}</td><td>{row.criticalEventCount}</td><td>{row.pendingWorkOrderCount}</td><td>{row.completedCount}</td><td>{row.overdueCount}</td></tr>)}</tbody></table></div></section>; }
function DistributionLegend({ values }: { values: Distribution }) {
  return <ul className="mini-distribution">{values.slice(0, 5).map((item) => <li key={item.name}><span>{item.name}</span><strong>{item.value} 起</strong></li>)}</ul>;
}
