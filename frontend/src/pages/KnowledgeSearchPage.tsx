import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { fastTrackApi, type KnowledgeRecord, type KnowledgeSearchResult, type VectorIndexStatus } from '../api/fast-track';
import { codeLabel, issueDisplayLabel, issueOptions } from '../ui/labels';

const empty: KnowledgeSearchResult = { retrievalMode: 'MYSQL_FILTER_KEYWORD', scoreType: 'RULE_BASED', embeddingModel: null, vectorStoreType: null, fallbackUsed: false, cases: [], sops: [] };

export function KnowledgeSearchPage() {
  const [keyword, setKeyword] = useState('分期手续费'); const [issueCode, setIssueCode] = useState('ISSUE_05'); const [result, setResult] = useState<KnowledgeSearchResult>(empty); const [status, setStatus] = useState<VectorIndexStatus>(); const [message, setMessage] = useState('');
  const loadStatus = () => void fastTrackApi.vectorIndexStatus().then(setStatus).catch(() => setStatus(undefined));
  useEffect(loadStatus, []);
  const search = () => void fastTrackApi.search({ keyword, issueCode }).then(setResult).catch((error) => setMessage(error instanceof Error ? error.message : '检索失败'));
  const rebuild = () => {
    if (!window.confirm('将重建演示向量索引；数据库中的知识数据不会被修改。是否继续？')) return;
    setMessage('正在重建索引…');
    void fastTrackApi.rebuildVectorIndex().then((value) => { setMessage(`索引完成：新增 ${value.created ?? 0}，跳过 ${value.skipped ?? 0}，失败 ${value.failed ?? 0}`); loadStatus(); }).catch((error) => setMessage(error instanceof Error ? error.message : '索引重建失败'));
  };
  return <main><div className="page-heading"><div><p className="eyebrow">向量检索演示</p><h1>知识检索</h1><p className="muted">数据库是正式知识的唯一事实来源；向量检索仅用于语义召回，故障时自动降级。</p></div></div>
    {status && <section className="panel"><h2>索引状态 <span className="tag status-tag">{codeLabel(status.demoMode)}</span></h2><p>可用：{status.indexReady ? '是' : '否'} · 向量存储：{status.vectorStoreType ?? '未配置'} · 模型：{status.embeddingModel ?? '未配置'} · 文档：{status.indexedDocumentCount}（案例 {status.indexedCaseCount} / 标准操作流程 {status.indexedSopCount}）</p><p className="muted">失败 {status.failedDocumentCount} · 过期 {status.staleDocumentCount} · 最后同步 {status.lastRebuildAt ?? '暂无'} · 非生产向量存储</p><button onClick={rebuild}>重建向量索引</button></section>}
    <section className="panel filters"><label>关键词<input value={keyword} onChange={(event) => setKeyword(event.target.value)} /></label><label>事件分类<select value={issueCode} onChange={(event) => setIssueCode(event.target.value)}>{issueOptions.map((issue) => <option key={issue.code} value={issue.code}>{issue.name}</option>)}</select></label><button onClick={search}>检索知识</button>{message && <p className="form-message">{message}</p>}</section>
    <section className="panel"><strong>检索模式：{codeLabel(result.retrievalMode)}</strong><small> · 评分：{codeLabel(result.scoreType)} · 向量模型：{result.embeddingModel ?? '未启用'} · 向量存储：{result.vectorStoreType ?? '未启用'} {result.fallbackUsed ? ' · 已降级到数据库规则检索' : ''}</small></section>
    <section className="two-column"><KnowledgeGroup title="相似历史案例" records={result.cases} /><KnowledgeGroup title="当前有效标准操作流程" records={result.sops} /></section>
  </main>;
}

function KnowledgeGroup({ title, records }: { title: string; records: KnowledgeRecord[] }) {
  return <article className="panel"><h2>{title}</h2>{records.length ? records.map((record) => { const id = record.caseId ?? record.sopId ?? ''; const label = record.title ?? record.sopName ?? id; return <p key={id}><Link to={record.caseId ? `/cases/${id}` : `/sops/${id}`}>{label}</Link><small>事件分类：{issueDisplayLabel(record.issueCode)}<br />语义分数：{show(record.vectorScore)} · 规则分：{show(record.ruleScore)} · 最终分：{show(record.finalScore ?? record.score)}<br />命中分块：{(record.matchedChunks ?? []).join('、') || '暂无'}<br />{(record.matchReasons ?? []).join('、') || '暂无匹配原因'}</small></p>; }) : <p className="muted">暂无匹配知识</p>}</article>;
}

const show = (value: number | null | undefined) => value == null ? '暂无数据' : value.toFixed(3);
