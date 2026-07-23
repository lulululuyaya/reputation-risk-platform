import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { fastTrackApi, type KnowledgeCandidate } from '../api/fast-track';
import { LoadError, Loading } from '../components/AsyncState';
import { useAssistantEventContext } from '../components/AssistantLauncher';
import { codeLabel } from '../ui/labels';

type CandidateAction = 'submit' | 'approve' | 'reject' | 'return' | 'archive' | 'publish';
type BusinessRecord = Record<string, unknown>;

const actionLabels: Record<CandidateAction, string> = { submit: '提交审核', approve: '审核通过', reject: '驳回', return: '退回修改', archive: '归档', publish: '发布正式知识' };

export function KnowledgeCandidateDetailPage() {
  const { candidateId = '' } = useParams();
  const [itemState, setItem] = useState<KnowledgeCandidate>();
  const [error, setError] = useState<string>();
  const [title, setTitle] = useState('');
  const [message, setMessage] = useState('');
  const loadedItem = itemState?.candidateId === candidateId ? itemState : undefined;
  useAssistantEventContext(loadedItem?.eventCode, !loadedItem && !error);
  const load = useCallback(async () => {
    try {
      const next = await fastTrackApi.knowledgeOne(candidateId);
      setItem(next);
      setTitle(next.title);
      setError(undefined);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '加载失败');
    }
  }, [candidateId]);
  useEffect(() => { void load(); }, [load]);
  const action = (name: CandidateAction) => void fastTrackApi.knowledgeAction(candidateId, name, { comment: actionLabels[name] })
    .then(() => { setMessage(`已${actionLabels[name]}`); void load(); })
    .catch((reason: Error) => setMessage(reason.message));
  const save = () => void fastTrackApi.editKnowledge(candidateId, { title })
    .then(() => { setMessage('标题已保存'); void load(); })
    .catch((reason: Error) => setMessage(reason.message));

  if (error && !loadedItem) return <main><LoadError message={error} onRetry={() => void load()} /></main>;
  if (!loadedItem) return <main><Loading /></main>;
  const item = loadedItem;
  const content = item.candidateContent ?? {};
  const source = item.sourceSummary ?? {};
  const editable = ['DRAFT', 'GENERATED', 'REJECTED'].includes(item.status);

  return <main>
    <Link className="back-link" to="/knowledge-candidates">← 返回知识候选</Link>
    <div className="page-heading"><div><p className="eyebrow">{item.candidateId} · {codeLabel(item.candidateType)} · {codeLabel(item.status)}</p><h1>{item.title}</h1><p className="muted">{item.disclaimer}</p></div></div>
    {message && <p className="form-message">{message}</p>}
    <section className="two-column">
      <article className="panel"><h2>来源证据</h2><Source title="来源事件" value={source.event} /><Source title="人工复核" value={source.review} /><Source title="部门路由" value={source.routing} /><Source title="来源工单" value={source.workOrder} /><Source title="处理反馈" value={source.feedback} /><Source title="操作时间线" value={source.timeline} /></article>
      <article className="panel"><h2>候选内容与审核</h2>{editable && <div className="candidate-title-editor"><label>候选标题<input value={title} onChange={(event) => setTitle(event.target.value)} /></label><button onClick={save}>保存标题</button></div>}<CandidatePreview content={content} /><div className="action-row">{editable && <button onClick={() => action('submit')}>提交审核</button>}{item.status === 'REVIEW_PENDING' && <><button onClick={() => action('approve')}>审核通过</button><button onClick={() => action('return')}>退回修改</button><button onClick={() => action('reject')}>驳回</button></>}{item.status === 'APPROVED' && <button onClick={() => action('publish')}>发布正式知识</button>}{['DRAFT', 'REJECTED', 'PUBLISHED'].includes(item.status) && <button className="secondary-button" onClick={() => action('archive')}>归档</button>}</div></article>
    </section>
  </main>;
}

function CandidatePreview({ content }: { content: BusinessRecord }) {
  const steps = Array.isArray(content.steps) ? content.steps.filter(isRecord) : [];
  if (steps.length > 0) return <div className="candidate-preview">
    <Fact label="适用业务" value={content.applicableBusinessCategory} />
    <Fact label="触发条件" value={content.triggerConditions} />
    <Fact label="不适用情形" value={content.exclusionConditions} />
    <h3>处置步骤</h3>
    <div className="candidate-step-list">{steps.map((step, index) => <section className="candidate-step-card" key={`${text(step.stepName)}-${index}`}>
      <div className="candidate-step-heading"><span>步骤 {text(step.order) || index + 1}</span><h4>{text(step.stepName) || '未命名步骤'}</h4></div>
      <Fact label="执行角色" value={step.executorRole} />
      <Fact label="操作说明" value={step.operationInstruction} />
      <Fact label="预期结果" value={step.expectedOutput} />
      <Fact label="办理时限" value={step.deadlineMinutes == null ? undefined : `${text(step.deadlineMinutes)} 分钟`} />
      <Fact label="所需证据" value={step.requiredEvidence} />
      <Fact label="人工审批" value={step.approvalRequired === true ? '需要' : '不需要'} />
      <Fact label="异常处理" value={step.failureHandling} />
    </section>)}</div>
  </div>;
  return <div className="candidate-preview">
    <Fact label="事件背景" value={content.eventBackground} />
    <Fact label="核心问题" value={content.coreIssue} />
    <Fact label="处置过程" value={content.handlingActions} />
    <Fact label="最终结果" value={content.finalResult} />
    <Fact label="有效经验" value={content.effectiveExperience} />
    <Fact label="问题与教训" value={content.problemsAndLessons} />
    {!hasReadableValue(content) && <p className="muted">暂无可展示的候选内容。</p>}
  </div>;
}

function Source({ title, value }: { title: string; value: unknown }) {
  return <div className="compact-form candidate-source"><h3>{title}</h3><ReadableValue value={value} /></div>;
}

function ReadableValue({ value }: { value: unknown }) {
  if (value == null || value === '' || (Array.isArray(value) && value.length === 0)) return <p className="muted">暂无记录</p>;
  if (typeof value === 'string' || typeof value === 'number' || typeof value === 'boolean') return <p>{display(value)}</p>;
  if (Array.isArray(value)) return <ul>{value.map((entry, index) => <li key={index}>{typeof entry === 'object' ? summarize(entry) : display(entry)}</li>)}</ul>;
  if (isRecord(value)) {
    const summaries = ['title', 'eventTitle', 'summary', 'content', 'reviewComment', 'routingReason', 'workOrderTitle', 'handlingResult', 'feedback', 'description']
      .map((key) => value[key]).filter(isDisplayable);
    return summaries.length ? <ul>{summaries.map((entry, index) => <li key={index}>{display(entry)}</li>)}</ul> : <p className="muted">暂无可展示内容</p>;
  }
  return <p className="muted">暂无可展示内容</p>;
}

function Fact({ label, value }: { label: string; value: unknown }) {
  if (!isDisplayable(value)) return null;
  return <div className="candidate-fact"><strong>{label}</strong><span>{display(value)}</span></div>;
}

function isRecord(value: unknown): value is BusinessRecord { return typeof value === 'object' && value !== null && !Array.isArray(value); }
function isDisplayable(value: unknown) { return value !== undefined && value !== null && value !== '' && (!Array.isArray(value) || value.length > 0); }
function text(value: unknown) { return typeof value === 'string' || typeof value === 'number' ? String(value) : ''; }
function display(value: unknown): string { if (Array.isArray(value)) return value.map(display).filter(Boolean).join('、'); if (typeof value === 'boolean') return value ? '是' : '否'; return text(value); }
function summarize(value: unknown): string { if (!isRecord(value)) return display(value); return display(value.title ?? value.eventTitle ?? value.summary ?? value.content ?? value.description) || '一条业务记录'; }
function hasReadableValue(content: BusinessRecord) { return ['eventBackground', 'coreIssue', 'handlingActions', 'finalResult', 'effectiveExperience', 'problemsAndLessons'].some((key) => isDisplayable(content[key])); }
