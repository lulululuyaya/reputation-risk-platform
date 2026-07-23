import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { fastTrackApi, type KnowledgeRecord } from '../api/fast-track';

export function CaseDetailPage() {
  const { caseId = '' } = useParams();
  const [item, setItem] = useState<KnowledgeRecord>();
  const [message, setMessage] = useState('');
  useEffect(() => { void fastTrackApi.caseOne(caseId).then(setItem); }, [caseId]);
  if (!item) return <main>加载案例…</main>;

  const content = item.content ?? {};
  return <main>
    <Link to="/cases">← 历史案例库</Link>
    <div className="page-heading">
      <div><p className="eyebrow">{item.caseId} · {item.version}</p><h1>{item.title}</h1><p className="muted">演示知识，不代表银行正式制度。</p></div>
      <button onClick={() => void fastTrackApi.createSopCandidate(caseId).then(value => setMessage(`已创建标准操作流程候选 ${value.candidateId}`))}>提炼为标准操作流程候选</button>
    </div>
    {message && <p className="form-message">{message}</p>}
    <section className="two-column">
      <article className="panel"><h2>案例概览</h2><Field title="事件背景" value={content.eventBackground} /><Field title="核心问题" value={content.coreIssue} /><Field title="处置过程" value={content.handlingActions} /><Field title="最终结果" value={content.finalResult} /></article>
      <article className="panel"><h2>经验与来源</h2><Field title="有效经验" value={content.effectiveExperience} /><Field title="经验教训" value={content.problemsAndLessons} /><SourceSummary sources={item.sources ?? []} /></article>
    </section>
  </main>;
}

function Field({ title, value }: { title: string; value: unknown }) {
  return <div className="compact-form"><h3>{title}</h3><p>{readable(value)}</p></div>;
}

function SourceSummary({ sources }: { sources: Array<Record<string, unknown>> }) {
  if (!sources.length) return <div className="compact-form"><h3>知识来源</h3><p className="muted">暂无可展示的来源说明。</p></div>;
  return <div className="compact-form"><h3>知识来源</h3><ul className="case-source-list">
    {sources.map((source, index) => <li key={index}>
      <strong>{sourceTypeLabel(source.source_type)}</strong>
      <p>{readable(source.source_summary) || '该来源已通过知识治理流程关联。'}</p>
    </li>)}
  </ul></div>;
}

function sourceTypeLabel(value: unknown) {
  const labels: Record<string, string> = { CANDIDATE: '审核通过的知识候选', EVENT: '关联舆情事件', WORK_ORDER: '关联处置工单', CASE: '历史案例', SOP: '标准操作流程' };
  return labels[String(value ?? '')] ?? '业务来源';
}

function readable(value: unknown): string {
  if (typeof value === 'string' || typeof value === 'number') return String(value);
  if (Array.isArray(value)) return value.map(readable).filter(Boolean).join('；');
  return '暂无内容';
}
