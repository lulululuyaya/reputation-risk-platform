import { useCallback, useEffect, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { eventsApi, type EventListQuery } from '../api/events';
import { fastTrackApi, type WorkflowSummary } from '../api/fast-track';
import { apiMode, isAccessDenied, isAuthenticationRequired } from '../api/client';
import type { EventQueryPage, EventQuerySortField, EventPlatformCode, EventSentimentScope, EventStatusCode, RiskLevelCode, SortDirection } from '../api/contract';
import { EmptyState, LoadError, Loading, NoResultsState, RefreshError } from '../components/AsyncState';
import { ForbiddenState } from '../components/ForbiddenState';
import { EventStatusTag, RiskTag } from '../components/StatusTag';
import { codeLabel, departmentLabel, eventSortFieldLabel, eventStatusLabel, issueDisplayLabel, platformLabel, riskLabel } from '../ui/labels';
import { pageMetaForLocation } from '../ui/navigation';

const statuses: EventStatusCode[] = ['NEW', 'ANALYZED', 'REVIEW', 'ROUTED', 'PROCESSING', 'OBSERVING', 'CLOSED', 'REOPENED'];
const risks: RiskLevelCode[] = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];
const platforms: EventPlatformCode[] = ['WEIBO', 'XIAOHONGSHU', 'DOUYIN', 'KUAISHOU', 'BAIDU_TIEBA', 'ZHIHU', 'DAXIANG_NEWS', 'HEIMAO', 'NATION_12315', 'FINANCE_OBSERVER'];
const sortFields: EventQuerySortField[] = ['lastPublishedAt', 'firstPublishedAt', 'updatedAt', 'currentRiskLevel', 'potentialRiskLevel', 'contentCount'];
const sentimentScopes: Array<{ value: EventSentimentScope; label: string }> = [{ value: 'NEGATIVE', label: '负向处置事件' }, { value: 'ALL', label: '全部事件' }, { value: 'POSITIVE', label: '正向事件' }];

function optional(value: string | null) { return value?.trim() || undefined; }
function positive(value: string | null, fallback: number, maximum?: number) { const parsed = Number(value); return Number.isInteger(parsed) && parsed > 0 && (!maximum || parsed <= maximum) ? parsed : fallback; }
function listQuery(search: URLSearchParams): EventListQuery {
  return {
    pageNo: positive(search.get('pageNo'), 1), pageSize: positive(search.get('pageSize'), 20, 100), keyword: optional(search.get('keyword')),
    status: optional(search.get('status')) as EventStatusCode | undefined, currentRiskLevel: optional(search.get('currentRiskLevel')) as RiskLevelCode | undefined,
    potentialRiskLevel: optional(search.get('potentialRiskLevel')) as RiskLevelCode | undefined, businessCategoryCode: optional(search.get('businessCategoryCode')),
    platformCode: optional(search.get('platformCode')) as EventPlatformCode | undefined, publishedFrom: optional(search.get('publishedFrom')), publishedTo: optional(search.get('publishedTo')),
    sentimentScope: (optional(search.get('sentimentScope')) as EventSentimentScope | undefined) ?? 'NEGATIVE',
    sortBy: (optional(search.get('sortBy')) as EventQuerySortField | undefined) ?? 'lastPublishedAt', sortDirection: (optional(search.get('sortDirection')) as SortDirection | undefined) ?? 'DESC',
  };
}

export function EventsPage() {
  const [searchParams, setSearchParams] = useSearchParams(); const query = useMemo(() => listQuery(searchParams), [searchParams]);
  const [result, setResult] = useState<EventQueryPage>(); const [workflows, setWorkflows] = useState<Record<string, WorkflowSummary>>({}); const [error, setError] = useState<string>(); const [refreshError, setRefreshError] = useState<string>(); const [forbidden, setForbidden] = useState(false); const [authenticationRequired, setAuthenticationRequired] = useState(false);
  const load = useCallback(async () => {
    setRefreshError(undefined); setForbidden(false); setAuthenticationRequired(false);
    try {
      const events = await eventsApi.list(query);
      const summaries = apiMode === 'real' ? await fastTrackApi.workflowSummaries() : [];
      setResult(events); setWorkflows(Object.fromEntries(summaries.map(item => [item.eventId, item]))); setError(undefined);
    }
    catch (reason) {
      if (isAccessDenied(reason)) { setForbidden(true); return; }
      if (isAuthenticationRequired(reason)) { setAuthenticationRequired(true); return; }
      if (result) setRefreshError(reason instanceof Error ? reason.message : '刷新失败'); else setError(reason instanceof Error ? reason.message : '加载失败');
    }
  }, [query, result]);
  useEffect(() => { void load(); }, [query]); // eslint-disable-line react-hooks/exhaustive-deps
  const update = (key: keyof EventListQuery, value: string) => { const next = new URLSearchParams(searchParams); value ? next.set(key, value) : next.delete(key); if (key !== 'pageNo') next.delete('pageNo'); setSearchParams(next); };
  const changePage = (pageNo: number) => update('pageNo', String(pageNo));
  const hasFilters = Boolean(query.keyword || query.status || query.currentRiskLevel || query.potentialRiskLevel || query.businessCategoryCode || query.platformCode || query.publishedFrom || query.publishedTo || query.sentimentScope !== 'NEGATIVE');
  const presentation = pageMetaForLocation({ pathname: '/events', search: searchParams.toString() ? `?${searchParams.toString()}` : '' });
  if (forbidden) return <main><ForbiddenState /></main>;
  if (authenticationRequired) return <main><Loading /></main>;
  if (error && !result) return <main><LoadError message={error} onRetry={() => void load()} /></main>;
  return <main><div className="page-heading"><div><p className="eyebrow">事件数据</p><h1>{presentation.title}</h1><p className="muted">{query.status === 'REVIEW' ? '展示待人工复核的事件；复核结论仍以服务端资源权限和状态机为准。' : query.status === 'OBSERVING' ? '展示处于观察跟踪中的事件；不会由前端自动改变事件状态。' : '只读展示已生成的正式事件结果。'}</p></div></div>
    {refreshError && <RefreshError message={refreshError} onRetry={() => void load()} />}
    <section className="panel filters">
      <label>关键词<input value={query.keyword ?? ''} onChange={(event) => update('keyword', event.target.value)} /></label>
      <label>舆情范围<select value={query.sentimentScope} onChange={(event) => update('sentimentScope', event.target.value)}>{sentimentScopes.map((scope) => <option key={scope.value} value={scope.value}>{scope.label}</option>)}</select></label>
      <label>事件状态<select value={query.status ?? ''} onChange={(event) => update('status', event.target.value)}><option value="">全部</option>{statuses.map((value) => <option key={value} value={value}>{eventStatusLabel(value)}</option>)}</select></label>
      <label>当前风险<select value={query.currentRiskLevel ?? ''} onChange={(event) => update('currentRiskLevel', event.target.value)}><option value="">全部</option>{risks.map((value) => <option key={value} value={value}>{riskLabel(value)}</option>)}</select></label>
      <label>潜在风险<select value={query.potentialRiskLevel ?? ''} onChange={(event) => update('potentialRiskLevel', event.target.value)}><option value="">全部</option>{risks.map((value) => <option key={value} value={value}>{riskLabel(value)}</option>)}</select></label>
      <label>业务分类<input value={query.businessCategoryCode ?? ''} onChange={(event) => update('businessCategoryCode', event.target.value)} placeholder="输入业务分类" /></label>
      <label>平台<select value={query.platformCode ?? ''} onChange={(event) => update('platformCode', event.target.value)}><option value="">全部</option>{platforms.map((value) => <option key={value} value={value}>{platformLabel(value)}</option>)}</select></label>
      <label>发布时间从<input type="datetime-local" value={query.publishedFrom?.slice(0, 16) ?? ''} onChange={(event) => update('publishedFrom', event.target.value ? `${event.target.value}:00.000+08:00` : '')} /></label>
      <label>发布时间至<input type="datetime-local" value={query.publishedTo?.slice(0, 16) ?? ''} onChange={(event) => update('publishedTo', event.target.value ? `${event.target.value}:00.000+08:00` : '')} /></label>
      <label>排序<select value={query.sortBy} onChange={(event) => update('sortBy', event.target.value)}>{sortFields.map((value) => <option key={value} value={value}>{eventSortFieldLabel(value)}</option>)}</select></label>
      <label>方向<select value={query.sortDirection} onChange={(event) => update('sortDirection', event.target.value)}><option value="DESC">降序</option><option value="ASC">升序</option></select></label>
    </section>
    {!result ? <Loading /> : result.items.length === 0 ? (hasFilters ? <NoResultsState /> : <EmptyState />) : <><section className="panel table-panel"><table><thead><tr><th>事件</th><th>工作流状态</th><th>当前 / 潜在风险</th><th>业务分类 / 事件分类</th><th>主责部门</th><th>工单 / 知识</th><th>更新时间</th></tr></thead><tbody>{result.items.map((event) => { const flow=workflows[event.eventId]; const requiresDisposal = event.eventSentiment === 'NEGATIVE'; return <tr key={event.eventId}><td><Link to={`/events/${event.eventId}`}>{event.title}</Link><small>{event.eventCode}</small></td><td><EventStatusTag status={(flow?.workflowStatus ?? event.status) as EventStatusCode}/><small>{flow?.reviewStatus?'已复核':'未开始'} · {flow?.routingStatus?'已路由':'未路由'}</small></td><td>{requiresDisposal ? <><RiskTag level={event.currentRiskLevel} /> / <RiskTag level={event.potentialRiskLevel} /><small>{riskSourceLabel(event.riskAssessmentSource)}</small></> : <><span className="muted">—</span><small>{event.eventSentiment === 'POSITIVE' ? '正向事件，不进入风险处置' : '中性事件，暂不进入风险处置'}</small></>}</td><td>{event.businessCategoryName ?? event.businessCategoryCode}<small>{issueDisplayLabel(event.issueCode)}</small></td><td>{flow?.primaryDepartmentCode ? departmentLabel(flow.primaryDepartmentCode) : '待路由'}</td><td>{flow?.workOrderStatus ? codeLabel(flow.workOrderStatus) : '无工单'}<small>{flow?.hasKnowledgeCandidate?'已有知识候选':'未生成知识候选'}</small></td><td>{new Date(event.updatedAt).toLocaleString('zh-CN')}</td></tr>; })}</tbody></table></section><Pagination pageNo={result.page.pageNo} totalPages={result.page.totalPages} onChange={changePage} /></>}
  </main>;
}
const riskSourceLabel = (source: string) => source === 'FORMAL_M4' ? '事件级风险评估结果' : '聚合风险摘要，待人工复核';

function Pagination({ pageNo, totalPages, onChange }: { pageNo: number; totalPages: number; onChange: (page: number) => void }) {
  if (totalPages <= 1) return null;
  return <div className="pagination"><button disabled={pageNo <= 1} onClick={() => onChange(pageNo - 1)}>上一页</button><span>第 {pageNo} / {totalPages} 页</span><button disabled={pageNo >= totalPages} onClick={() => onChange(pageNo + 1)}>下一页</button></div>;
}
