import { useState } from 'react';
import { Link } from 'react-router-dom';
import { fastTrackApi, type KnowledgeRecord, type KnowledgeSearchResult } from '../api/fast-track';
import { issueDisplayLabel, issueOptions } from '../ui/labels';
import { getMatchReasonLabel, normalizeBusinessTitle } from '../utils/businessTextDisplay';

const empty: KnowledgeSearchResult = { retrievalMode: 'MYSQL_FILTER_KEYWORD', scoreType: 'RULE_BASED', embeddingModel: null, vectorStoreType: null, fallbackUsed: false, cases: [], sops: [] };

export function KnowledgeSearchPage() {
  const [keyword, setKeyword] = useState('分期手续费'); const [issueCode, setIssueCode] = useState('ISSUE_05'); const [result, setResult] = useState<KnowledgeSearchResult>(empty); const [message, setMessage] = useState('');
  const search = () => void fastTrackApi.search({ keyword, issueCode }).then(setResult).catch((error) => setMessage(error instanceof Error ? error.message : '检索失败'));
  return <main><div className="page-heading"><div><p className="eyebrow">处置知识辅助</p><h1>知识检索</h1><p className="muted">为人工研判和处置计划提供历史案例与标准操作流程参考。</p></div></div>
    <section className="panel filters"><label>关键词<input value={keyword} onChange={(event) => setKeyword(event.target.value)} /></label><label>事件分类<select value={issueCode} onChange={(event) => setIssueCode(event.target.value)}>{issueOptions.map((issue) => <option key={issue.code} value={issue.code}>{issue.name}</option>)}</select></label><button onClick={search}>检索知识</button>{message && <p className="form-message">{message}</p>}</section>
    <section className="two-column"><KnowledgeGroup title="相似历史案例" records={result.cases} /><KnowledgeGroup title="当前有效标准操作流程" records={result.sops} /></section>
  </main>;
}

function KnowledgeGroup({ title, records }: { title: string; records: KnowledgeRecord[] }) {
  return <article className="panel"><h2>{title}</h2>{records.length ? records.map((record) => { const id = record.caseId ?? record.sopId ?? ''; const label = normalizeBusinessTitle(record.title ?? record.sopName ?? id); return <p key={id}><Link to={record.caseId ? `/cases/${id}` : `/sops/${id}`}>{label}</Link><small>事件分类：{issueDisplayLabel(record.issueCode)}<br />匹配依据：{(record.matchReasons ?? []).map(getMatchReasonLabel).join('、') || '暂无匹配原因'}</small></p>; }) : <p className="muted">暂无匹配知识</p>}</article>;
}
