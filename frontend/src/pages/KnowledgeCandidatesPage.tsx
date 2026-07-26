import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { fastTrackApi, type KnowledgeCandidate } from '../api/fast-track';
import { LoadError, Loading } from '../components/AsyncState';
import { RiskTag } from '../components/StatusTag';
import { businessCategoryDisplayLabel, codeLabel, departmentLabel, issueDisplayLabel } from '../ui/labels';

const candidateTypes = ['CASE', 'SOP', 'CASE_AND_SOP'] as const;
const candidateStatuses = ['REVIEW_PENDING', 'DRAFT', 'GENERATED'] as const;

export function KnowledgeCandidatesPage() {
  const [items, setItems] = useState<KnowledgeCandidate[]>();
  const [status, setStatus] = useState('');
  const [type, setType] = useState('');
  const [keyword, setKeyword] = useState('');
  const [error, setError] = useState<string>();
  const [refreshing, setRefreshing] = useState(false);

  const load = useCallback(async () => {
    setRefreshing(true);
    try {
      setItems((await fastTrackApi.knowledge({ status, candidateType: type, keyword, page: 1, size: 100 })).items);
      setError(undefined);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : '加载失败');
    } finally {
      setRefreshing(false);
    }
  }, [status, type, keyword]);

  useEffect(() => { void load(); }, [load]);

  if (error && !items) return <main><LoadError message={error} onRetry={() => void load()} /></main>;
  if (!items) return <main><Loading /></main>;

  const count = (code: string) => items.filter((item) => item.status === code).length;
  return <main>
    <div className="page-heading">
      <div><p className="muted">候选内容须经审核后，方可沉淀为正式案例或标准操作流程。</p></div>
      <button className="secondary-button" disabled={refreshing} onClick={() => void load()}>{refreshing ? '更新中…' : '更新候选列表'}</button>
    </div>
    <section className="metric-grid"><Metric label="草稿" value={count('DRAFT')} /><Metric label="已生成" value={count('GENERATED')} /><Metric label="待审核" value={count('REVIEW_PENDING')} /><Metric label="已发布" value={count('PUBLISHED')} /></section>
    <section className="panel filters">
      <label>类型<select value={type} onChange={(event) => setType(event.target.value)}><option value="">全部</option>{candidateTypes.map((value) => <option key={value} value={value}>{codeLabel(value)}</option>)}</select></label>
      <label>状态<select value={status} onChange={(event) => setStatus(event.target.value)}><option value="">全部</option>{candidateStatuses.map((value) => <option key={value} value={value}>{codeLabel(value)}</option>)}</select></label>
      <label>关键词<input value={keyword} onChange={(event) => setKeyword(event.target.value)} /></label>
    </section>
    <section className="panel table-panel"><table><thead><tr><th>候选</th><th>来源</th><th>业务 / 事件分类</th><th>主责部门</th><th>状态</th><th>创建时间</th></tr></thead><tbody>{items.map((item) => <tr key={item.candidateId}>
      <td><Link to={`/knowledge-candidates/${item.candidateId}`}>{item.candidateId}</Link><small>{codeLabel(item.candidateType)} · {item.title}</small></td>
      <td><Link to={`/events/${item.eventCode}`}>{item.eventCode}</Link><small>{item.workOrderId ?? '无来源工单'}</small></td>
      <td>{businessCategoryDisplayLabel(item.businessCategoryCode)}<small>{item.currentRiskLevel && <RiskTag level={item.currentRiskLevel} />} {issueDisplayLabel(item.issueCode)}</small></td>
      <td>{item.primaryDepartmentCode ? departmentLabel(item.primaryDepartmentCode) : '待确认'}</td>
      <td><span className="tag status-tag">{codeLabel(item.status)}</span></td><td>{time(item.createdAt)}</td>
    </tr>)}</tbody></table></section>
  </main>;
}

function Metric({ label, value }: { label: string; value: number }) { return <article className="metric metric-work"><span>{label}</span><strong>{value}</strong><small>候选状态</small></article>; }
const time = (value: string) => new Date(value).toLocaleString('zh-CN');
