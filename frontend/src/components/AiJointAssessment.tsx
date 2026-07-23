import { Component, useEffect, useState, type ReactNode } from 'react';
import { isNotFound } from '../api/client';
import { fastTrackApi, type MultiAgentAssessment, type MultiAgentRun } from '../api/fast-track';
import { useIdentity } from '../auth/IdentityProvider';
import { canUseDemoAction, demoActionDeniedText } from '../auth/rolePolicy';
import { departmentLabel, issueDisplayLabel, codeLabel } from '../ui/labels';
import { RiskTag } from './StatusTag';

type AssessmentState = 'loading' | 'ready' | 'empty' | 'error';
type Dimension = 'appeal' | 'risk' | 'routing' | 'handling';

const dimensionLabels: Record<Dimension, string> = { appeal: '诉求识别', risk: '风险研判', routing: '部门建议', handling: '处置建议' };

// ── Error boundary: prevents an optional AI module crash from taking down the page ──

export class AiJointAssessmentErrorBoundary extends Component<{ children: ReactNode; eventId: string }, { error: string | null }> {
  constructor(props: { children: ReactNode; eventId: string }) { super(props); this.state = { error: null }; }
  static getDerivedStateFromError(error: Error) { return { error: error.message }; }
  render() {
    if (this.state.error) {
      return <section className="panel ai-joint-assessment"><div className="section-heading"><div><p className="eyebrow">AI 智能体联合研判</p><h2>AI 联合研判</h2></div></div><p className="muted">AI 联合研判暂时不可用，不影响人工复核、部门路由和工单处理。</p></section>;
    }
    return this.props.children;
  }
}

// ── Data normalization: converts any shape into a clean string array ──

export function normalizeStringArray(value: unknown): string[] {
  if (value === null || value === undefined) return [];
  if (Array.isArray(value)) return value.map((item) => String(item));
  if (typeof value === 'string') {
    const trimmed = value.trim();
    if (!trimmed) return [];
    // Try parsing as JSON array first (e.g., "[\"信用卡中心\",\"消费者权益保护部\"]")
    if (trimmed.startsWith('[')) {
      try {
        const parsed = JSON.parse(trimmed);
        if (Array.isArray(parsed)) return parsed.map((item: unknown) => String(item));
      } catch { /* not valid JSON */ }
    }
    // Comma-separated string (e.g., "信用卡中心,消费者权益保护部")
    if (trimmed.includes(',')) return trimmed.split(',').map((s) => s.trim()).filter(Boolean);
    // Single value string (e.g., "信用卡中心")
    return [trimmed];
  }
  // Object with code/name (e.g., { code: "OU-A", name: "消费者权益保护部" })
  if (typeof value === 'object' && value !== null) {
    const obj = value as Record<string, unknown>;
    if (typeof obj.code === 'string') return [obj.code];
    if (typeof obj.name === 'string') return [obj.name];
  }
  return [];
}

function normalizeRiskSummary(value: unknown): unknown {
  // riskSummary should be an array, but may come as string or other shapes
  if (value === null || value === undefined) return [];
  if (Array.isArray(value)) return value;
  if (typeof value === 'string') {
    try {
      const parsed = JSON.parse(value);
      if (Array.isArray(parsed)) return parsed;
    } catch { /* not JSON */ }
    return [value];
  }
  return [];
}

export function AiJointAssessment({ eventId }: { eventId: string }) {
  const { user } = useIdentity();
  const canGenerate = canUseDemoAction(user, 'RUN_MULTI_AGENT');
  const [assessment, setAssessment] = useState<MultiAgentAssessment>();
  const [state, setState] = useState<AssessmentState>('loading');
  const [message, setMessage] = useState('');
  const [activeDimension, setActiveDimension] = useState<Dimension>('appeal');
  const [generating, setGenerating] = useState(false);

  const load = () => {
    setState('loading');
    void fastTrackApi.latestMultiAgent(eventId).then((value) => { setAssessment(value); setState('ready'); }).catch((error) => {
      setAssessment(undefined);
      setState(isNotFound(error) ? 'empty' : 'error');
    });
  };
  useEffect(load, [eventId]); // eslint-disable-line react-hooks/exhaustive-deps

  const generate = () => {
    if (!canGenerate) { setMessage(demoActionDeniedText('RUN_MULTI_AGENT')); return; }
    setGenerating(true); setMessage('');
    void fastTrackApi.assessMultiAgent(eventId, { forceRegenerate: true, includeResponseDraft: true }).then((value) => {
      setAssessment(value); setState('ready'); setMessage('AI 辅助分析已更新，仍需人工确认后再进入处置流程。');
    }).catch(() => { setState('error'); setMessage('AI 辅助分析暂时不可用，不影响人工复核、部门路由和工单处理。'); }).finally(() => setGenerating(false));
  };

  return <section className="panel ai-joint-assessment" aria-labelledby="ai-joint-assessment-title">
    <div className="section-heading"><div><p className="eyebrow">AI 智能体联合研判</p><h2 id="ai-joint-assessment-title">AI 联合研判</h2><p className="muted">结果仅辅助人工判断，不会自动确认风险、路由、工单或结案。</p></div>{canGenerate && state !== 'loading' && <button type="button" className="secondary-button" disabled={generating} onClick={generate}>{generating ? '正在生成辅助分析…' : assessment ? '更新辅助分析' : '生成辅助分析'}</button>}</div>
    {message && <p className="form-message">{message}</p>}
    {state === 'loading' && <p className="muted">正在加载 AI 辅助分析……</p>}
    {state === 'empty' && <p className="muted">当前事件尚未生成 AI 辅助分析。{!canGenerate && ' 可继续完成人工复核、部门路由和工单处理。'}</p>}
    {state === 'error' && <p className="muted">AI 辅助分析暂时不可用，不影响人工复核、部门路由和工单处理。</p>}
    {state === 'ready' && assessment && <AssessmentContent assessment={assessment} activeDimension={activeDimension} onSelect={setActiveDimension} />}
  </section>;
}

function AssessmentContent({ assessment, activeDimension, onSelect }: { assessment: MultiAgentAssessment; activeDimension: Dimension; onSelect: (value: Dimension) => void }) {
  const unified = assessment.unifiedAssessment;
  // Normalize fields that may have inconsistent shapes from the API
  const assistDepartments = normalizeStringArray(unified.assistDepartments);
  const riskSummary = normalizeRiskSummary(unified.riskSummary);
  const appeal = resultFor(assessment, 'appeal');
  const risk = resultFor(assessment, 'risk');
  const handling = resultFor(assessment, 'handling');
  const usesRuleAssistance = assessment.provisional;
  const dimensions: Record<Dimension, Array<[string, string]>> = {
    appeal: compact([
      ['核心诉求', text(appeal?.output.coreAppeal) ?? unified.appealSummary ?? undefined],
      ['涉及业务', businessValue(appeal?.output.businessCategoryCode)],
      ['事件分类', issueValue(appeal?.output.issueCode) ?? issueDisplayLabel(unified.issueCode)],
      ['影响对象', text(appeal?.output.affectedScope)],
      ['需要补充核验', booleanHint(appeal?.output.manualReviewRequired)],
    ]),
    risk: compact([
      ['当前风险', riskValue(risk?.output.semanticCurrentRiskLevel) ?? riskDisplay(unified.currentRiskLevel)],
      ['潜在风险', riskValue(risk?.output.semanticPotentialRiskLevel) ?? riskDisplay(unified.potentialRiskLevel)],
      ['传播趋势', text(unified.trend) ? codeLabel(unified.trend!) : undefined],
      ['关键风险信号', text(risk?.output.riskSignals) ?? text(risk?.output.riskReason)],
      ['需要人工确认', unified.manualReviewRequired ? '是' : booleanHint(risk?.output.manualReviewRequired)],
    ]),
    routing: compact([
      ['建议主责部门', unified.primaryDepartment ? departmentLabel(unified.primaryDepartment) : undefined],
      ['建议协同部门', assistDepartments.length ? assistDepartments.map(departmentLabel).join('、') : undefined],
      ['路由理由', text(resultFor(assessment, 'routing')?.output.routeReason)],
      ['需要人工确认', '是，AI 建议不会替代人工路由确认。'],
    ]),
    handling: compact([
      ['建议动作', text(unified.recommendedNextAction) ?? text(handling?.output.recommendedAction)],
      ['建议优先级', text(handling?.output.urgency) ? codeLabel(String(handling?.output.urgency)) : undefined],
      ['建议完成时限', text(handling?.output.deadlineMinutes, '分钟')],
      ['建议沟通口径', text(handling?.output.communicationGuidance)],
      ['建议观察指标', safeListText(handling?.output.monitoringIndicators)],
    ]),
  };
  const currentDimension = dimensions[activeDimension];
  return <>
    <article className="ai-assessment-summary"><h3>综合结论</h3><p>{unified.appealSummary ?? '暂未生成综合业务结论。'}</p><div className="detail-meta"><span>当前风险：{unified.currentRiskLevel ? <RiskTag level={unified.currentRiskLevel as 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL'} /> : '暂未生成'}</span><span>潜在风险：{unified.potentialRiskLevel ? <RiskTag level={unified.potentialRiskLevel as 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL'} /> : '暂未生成'}</span><span>建议主责部门：{unified.primaryDepartment ? departmentLabel(unified.primaryDepartment) : '待人工补充'}</span><span>结果可信度：{assessment.overallConfidence ?? '暂无数据'}</span></div><p className="muted">{unified.manualReviewRequired ? '需要人工确认后再执行后续处置。' : '仍需人工确认后再执行后续处置。'}</p>{usesRuleAssistance && <p className="ai-assessment-notice">当前部分建议由规则辅助生成，需要人工重点核验。</p>}<div className="action-row"><a className="secondary-link-button" href="#handling-recommendation">采纳建议并生成工单草稿</a><a className="secondary-link-button" href="#handling-recommendation">部分采纳</a><span className="muted">采纳仅生成可编辑草稿，最终提交仍由人工完成。</span></div></article>
    <div className="ai-assessment-tabs" role="tablist" aria-label="AI 联合研判维度">{(Object.keys(dimensionLabels) as Dimension[]).map((dimension) => <button key={dimension} type="button" role="tab" aria-selected={activeDimension === dimension} className={activeDimension === dimension ? 'active' : ''} onClick={() => onSelect(dimension)}>✓ {dimensionLabels[dimension]}</button>)}</div>
    <article className="ai-assessment-dimension" role="tabpanel"><h3>{dimensionLabels[activeDimension]}</h3>{currentDimension.length ? <dl>{currentDimension.map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}</dl> : <p className="muted">该维度暂未生成足够的辅助分析，建议人工补充核验。</p>}</article>
  </>;
}

function resultFor(assessment: MultiAgentAssessment, kind: 'appeal' | 'risk' | 'routing' | 'handling'): MultiAgentRun | undefined {
  const keywords: Record<typeof kind, string[]> = { appeal: ['appeal'], risk: ['risk'], routing: ['route', 'routing', 'department'], handling: ['handling', 'recommendation'] };
  return assessment.agentResults.find((result) => keywords[kind].some((keyword) => result.agentKey.includes(keyword)));
}
function compact(values: Array<[string, string | undefined]>): Array<[string, string]> { return values.filter((value): value is [string, string] => Boolean(value[1])); }
function text(value: unknown, suffix = ''): string | undefined { if (value === null || value === undefined || value === '') return undefined; return `${String(value)}${suffix}`; }
function listText(value: unknown): string | undefined { const arr = normalizeStringArray(value); return arr.length ? arr.join('、') : undefined; }
function safeListText(value: unknown): string | undefined { return listText(value); }
function booleanHint(value: unknown): string | undefined { return value === true ? '是' : value === false ? '否' : undefined; }
function businessValue(value: unknown): string | undefined { return text(value) ? codeLabel(String(value)) : undefined; }
function issueValue(value: unknown): string | undefined { return text(value) ? issueDisplayLabel(String(value)) : undefined; }
function riskValue(value: unknown): string | undefined { return text(value) ? codeLabel(String(value)) : undefined; }
function riskDisplay(value: string | null): string | undefined { return value ? codeLabel(value) : undefined; }
