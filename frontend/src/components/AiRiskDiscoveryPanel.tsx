import { Link } from 'react-router-dom';
import type { EventQuerySummary, RiskLevelCode } from '../api/contract';
import type { WorkflowSummary } from '../api/fast-track';
import { EventStatusTag, RiskTag } from './StatusTag';

const riskWeight: Record<RiskLevelCode, number> = { LOW: 1, MEDIUM: 2, HIGH: 3, CRITICAL: 4 };

export function AiRiskDiscoveryPanel({ events, workflows }: { events: EventQuerySummary[]; workflows: WorkflowSummary[] }) {
  const workflowByEvent = new Map(workflows.map((workflow) => [workflow.eventId, workflow]));
  const priorityReview = events.filter((event) => event.status === 'REVIEW');
  const potentialCritical = events.filter((event) => event.potentialRiskLevel === 'CRITICAL');
  const routePending = events.filter((event) => {
    const workflow = workflowByEvent.get(event.eventId);
    return event.status === 'REVIEW' && workflow && !workflow.primaryDepartmentCode;
  });
  const priorityEvents = [...events]
    .filter((event) => event.eventSentiment === 'NEGATIVE')
    .sort((left, right) => priorityScore(right, workflowByEvent.get(right.eventId)) - priorityScore(left, workflowByEvent.get(left.eventId)))
    .slice(0, 5);

  return <section className="panel ai-risk-discovery" aria-labelledby="ai-risk-discovery-title">
    <div className="section-heading"><div><p className="eyebrow">AI 智能体风险发现</p><h2 id="ai-risk-discovery-title">优先关注的风险线索</h2><p className="muted">基于现有事件风险、人工复核与部门路由状态整理；仍需人工确认后进入处置流程。</p></div></div>
    <div className="ai-risk-metrics">
      <DiscoveryMetric to="/events?potentialRiskLevel=CRITICAL" label="潜在重大风险" value={potentialCritical.length} hint="按潜在风险筛选" />
      <DiscoveryMetric to="/events?status=REVIEW" label="建议优先复核" value={priorityReview.length} hint="进入待复核事件" />
      <DiscoveryMetric to="/events?status=REVIEW" label="部门路由待确认" value={routePending.length} hint="进入待复核事件确认路由" />
    </div>
    <div className="ai-risk-event-list"><h3>建议优先关注的事件</h3>{priorityEvents.length ? <ul className="code-list">{priorityEvents.map((event) => {
      const workflow = workflowByEvent.get(event.eventId);
      return <li key={event.eventId}><div><Link to={`/events/${event.eventId}`}>{event.title}</Link><small>当前风险：<RiskTag level={event.currentRiskLevel} /> · 潜在风险：<RiskTag level={event.potentialRiskLevel} /> · <EventStatusTag status={event.status} /></small><p>{discoveryHint(event, workflow)}</p><small>更新时间：{new Date(event.updatedAt).toLocaleString('zh-CN')}</small></div><Link className="secondary-link-button" to={`/events/${event.eventId}`}>查看事件</Link></li>;
    })}</ul> : <p className="muted">当前范围内暂无需要优先关注的负向事件。</p>}</div>
  </section>;
}

function DiscoveryMetric({ to, label, value, hint }: { to: string; label: string; value: number; hint: string }) {
  return <Link className="ai-risk-metric" to={to}><span>{label}</span><strong>{value}</strong><small>{hint} →</small></Link>;
}

function priorityScore(event: EventQuerySummary, workflow: WorkflowSummary | undefined) {
  const escalation = riskWeight[event.potentialRiskLevel] > riskWeight[event.currentRiskLevel] ? 10 : 0;
  const review = event.status === 'REVIEW' ? 5 : 0;
  const route = !workflow?.primaryDepartmentCode ? 2 : 0;
  return escalation + review + route + riskWeight[event.potentialRiskLevel];
}

function discoveryHint(event: EventQuerySummary, workflow: WorkflowSummary | undefined) {
  if (riskWeight[event.potentialRiskLevel] > riskWeight[event.currentRiskLevel]) return '潜在风险高于当前风险，建议优先完成事实核验。';
  if (!workflow?.primaryDepartmentCode) return '尚未确认主责部门，建议人工确认部门路由。';
  if (event.status === 'REVIEW') return '事件等待人工复核结论后进入下一步处置。';
  return '已形成风险与处置状态，建议持续关注后续变化。';
}
