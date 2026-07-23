import { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { eventsApi } from '../api/events';
import { demoWorkflowApi, type DemoRouting, type DemoWorkflow, type TimelineItem } from '../api/demo-workflow';
import { fastTrackApi, type HandlingRecommendation, type KnowledgeRecord, type MultiAgentAssessment, type MultiAgentRun } from '../api/fast-track';
import { isAccessDenied, isAuthenticationRequired, isInternalError, isNotFound } from '../api/client';
import type { EventContent, EventContentPage, EventContentSortField, EventQueryDetail, RiskLevelCode, SortDirection } from '../api/contract';
import { LoadError, Loading, RefreshError } from '../components/AsyncState';
import { ForbiddenState } from '../components/ForbiddenState';
import { EventStatusTag, RiskTag } from '../components/StatusTag';
import { businessCategoryDisplayLabel, codeLabel, departmentLabel, departmentOptions, eventContentSortFieldLabel, issueDisplayLabel, platformLabel } from '../ui/labels';
import { useAssistantEventContext } from '../components/AssistantLauncher';
import { useIdentity } from '../auth/IdentityProvider';
import { canUseDemoAction, demoActionDeniedText } from '../auth/rolePolicy';

type DetailState = 'forbidden' | 'authentication' | 'notFound' | 'integrity' | undefined;
const contentSorts: EventContentSortField[] = ['publishedAt', 'currentRiskLevel', 'potentialRiskLevel'];
const reviewSelectUnset = '__USE_MODEL__';

export function EventDetailPage() {
  const { user } = useIdentity();
  const { eventId = '' } = useParams(); const [event, setEvent] = useState<EventQueryDetail>(); const [contents, setContents] = useState<EventContentPage>();
  const [workflow, setWorkflow] = useState<DemoWorkflow>(); const [timeline, setTimeline] = useState<TimelineItem[]>([]); const [actionError, setActionError] = useState<string>(); const [actionBusy, setActionBusy] = useState(false);
  const [knowledge, setKnowledge] = useState<{ retrievalMode?: string; fallbackUsed?: boolean; cases: KnowledgeRecord[]; sops: KnowledgeRecord[] }>({ cases: [], sops: [] });
  const [reviewCurrent, setReviewCurrent] = useState(''); const [reviewPotential, setReviewPotential] = useState(''); const [reviewComment, setReviewComment] = useState(''); const [recommendation, setRecommendation] = useState<DemoRouting>(); const [routePrimary, setRoutePrimary] = useState(''); const [routeAssist, setRouteAssist] = useState(''); const [feedback, setFeedback] = useState(''); const [observation, setObservation] = useState('');
  const [error, setError] = useState<string>(); const [refreshError, setRefreshError] = useState<string>(); const [state, setState] = useState<DetailState>();
  const [showAssociationStats, setShowAssociationStats] = useState(false);
  const [pageNo, setPageNo] = useState(1); const [sortBy, setSortBy] = useState<EventContentSortField>('publishedAt'); const [sortDirection, setSortDirection] = useState<SortDirection>('ASC');
  const refresh = useCallback(async () => {
    setRefreshError(undefined); setState(undefined);
    try { const [detail, members] = await Promise.all([eventsApi.get(eventId), eventsApi.contents(eventId, { pageNo, pageSize: 20, sortBy, sortDirection })]); setEvent(detail); setContents(members); setError(undefined); void refreshWorkflow(); void fastTrackApi.search({ eventCode: eventId, eventTitle: detail.title, eventSummary: detail.fullSummary, issueCode: detail.issueCode ?? undefined, businessCategory: detail.businessCategoryCode ?? undefined, riskLevels: detail.eventSentiment === 'NEGATIVE' ? [detail.currentRiskLevel] : [] }).then((value) => setKnowledge({ ...value, cases: value.cases ?? [], sops: value.sops ?? [] })).catch(() => setKnowledge({ cases: [], sops: [] })); }
    catch (reason) {
      if (isAccessDenied(reason)) { setState('forbidden'); return; }
      if (isAuthenticationRequired(reason)) { setState('authentication'); return; }
      if (isNotFound(reason)) { setState('notFound'); return; }
      if (isInternalError(reason)) { setState('integrity'); return; }
      if (event) setRefreshError(reason instanceof Error ? reason.message : '刷新失败'); else setError(reason instanceof Error ? reason.message : '加载失败');
    }
  }, [event, eventId, pageNo, sortBy, sortDirection]);
  const refreshWorkflow = useCallback(async () => { try { const [next, logs] = await Promise.all([demoWorkflowApi.overview(eventId), demoWorkflowApi.timeline(eventId)]); setWorkflow(next); setTimeline(logs); } catch { setWorkflow(undefined); } }, [eventId]);
  const action = async (work: () => Promise<unknown>) => { setActionBusy(true); setActionError(undefined); try { await work(); await refreshWorkflow(); } catch (reason) { setActionError(reason instanceof Error ? reason.message : '操作失败'); } finally { setActionBusy(false); } };
  useEffect(() => { setEvent(undefined); setContents(undefined); void refresh(); }, [eventId]); // eslint-disable-line react-hooks/exhaustive-deps
  useEffect(() => { if (event) void refresh(); }, [pageNo, sortBy, sortDirection]); // eslint-disable-line react-hooks/exhaustive-deps
  useAssistantEventContext(event?.eventId === eventId ? event.eventId : undefined, !event && !error && !state);
  if (state === 'forbidden') return <main><ForbiddenState /></main>;
  if (state === 'authentication') return <main><LoadError message="登录状态已失效，请切换账户重新登录后再打开事件详情。" onRetry={() => void refresh()} /></main>;
  if (state === 'notFound') return <main><LoadError message="资源不存在。" onRetry={() => void refresh()} /></main>;
  if (state === 'integrity') return <main><LoadError message="事件数据异常，无法展示伪正常详情。" onRetry={() => void refresh()} /></main>;
  if (error && !event) return <main><LoadError message={error} onRetry={() => void refresh()} /></main>;
  if (!event || !contents) return <main><Loading /></main>;
  const requiresDisposal = event.eventSentiment === 'NEGATIVE';
  const stats = event.memberContentStats;
  const allRelatedContentCount = stats.allRelatedContentCount ?? stats.totalCount;
  const allRelatedPlatformCount = stats.allRelatedPlatformCount ?? stats.platformCount;
  const allRelatedPublisherCount = stats.allRelatedPublisherCount ?? 0;
  const relatedDiscussionCount = Math.max(0, allRelatedContentCount - stats.primaryContentCount);
  const riskSourceLabel = event.riskAssessmentSource === 'FORMAL_M4' ? '事件级风险评估结果' : '事件聚合风险摘要，待人工复核';
  const machineHint = requiresDisposal ? '负向倾向，建议人工复核。' : '暂未识别负向处置倾向，建议持续观察。';
  const updateSort = (nextSort: EventContentSortField, nextDirection: SortDirection) => { setPageNo(1); setSortBy(nextSort); setSortDirection(nextDirection); };
  const canReview = canUseDemoAction(user, 'SUBMIT_REVIEW');
  const canRoute = canUseDemoAction(user, 'CONFIRM_ROUTING');
  const canCreateWorkOrder = canUseDemoAction(user, 'CREATE_WORK_ORDER');
  const canObserve = canUseDemoAction(user, 'OBSERVE_EVENT');
  const modelCurrentRisk = workflow?.risk.currentRiskLevel ?? event.currentRiskLevel;
  const modelPotentialRisk = workflow?.risk.potentialRiskLevel ?? event.potentialRiskLevel;
  const latestReview = workflow?.latestReview;
  const effectiveCurrentRisk = latestReview?.manualCurrentRiskLevel ?? latestReview?.modelCurrentRiskLevel ?? modelCurrentRisk;
  const effectivePotentialRisk = latestReview?.manualPotentialRiskLevel ?? latestReview?.modelPotentialRiskLevel ?? modelPotentialRisk;
  const reviewCurrentValue = reviewCurrent || effectiveCurrentRisk;
  const reviewPotentialValue = reviewPotential || effectivePotentialRisk;
  const selectedCurrentRisk = reviewCurrentValue;
  const selectedPotentialRisk = reviewPotentialValue;
  const submitReview = async () => {
    setActionBusy(true); setActionError(undefined);
    try {
      await demoWorkflowApi.review(eventId, {
        reviewDecision: selectedCurrentRisk !== modelCurrentRisk || selectedPotentialRisk !== modelPotentialRisk ? 'MODIFIED' : 'CONFIRMED',
        manualCurrentRiskLevel: selectedCurrentRisk,
        manualPotentialRiskLevel: selectedPotentialRisk,
        reviewComment,
      });
      setReviewCurrent(selectedCurrentRisk); setReviewPotential(selectedPotentialRisk); setReviewComment('');
      await refresh();
      await refreshWorkflow();
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : '人工复核提交失败');
    } finally {
      setActionBusy(false);
    }
  };
  return <main><Link className="back-link" to="/events">← 返回事件列表</Link><div className="page-heading"><div><p className="eyebrow">{event.eventCode}</p><h1>{event.title}</h1><p className="muted">{issueDisplayLabel(event.issueCode)} · <EventStatusTag status={event.status} /></p></div><button className="secondary-button" onClick={() => void refresh()}>更新事件详情</button></div>
    {refreshError && <RefreshError message={refreshError} onRetry={() => void refresh()} />}
    <section className="panel"><div className="section-heading"><div><h2>事件摘要</h2><p>{event.fullSummary}</p></div><button className="secondary-button" type="button" aria-expanded={showAssociationStats} onClick={() => setShowAssociationStats(value => !value)}>{showAssociationStats ? '收起整体关联' : '查看整体关联'}</button></div><div className="detail-meta"><span>业务分类：{event.businessCategoryName ?? event.businessCategoryCode}</span><span>核心舆情：{stats.primaryContentCount} 条</span><span>涉及平台：{stats.platformCount} 个</span><span>主责部门：{event.primaryDepartment?.name ?? '待路由'}</span><span>人工复核：{latestReview ? codeLabel(latestReview.reviewDecision) : '暂无人工复核'}</span></div>{showAssociationStats && <div className="association-summary" role="region" aria-label="事件整体关联统计"><span>全部关联内容：{allRelatedContentCount} 条</span><span>全部涉及平台：{allRelatedPlatformCount} 个</span><span>发布者账号：{allRelatedPublisherCount} 个</span><span>相关转发及讨论：{relatedDiscussionCount} 条</span></div>}</section>
    <section className="two-column"><article className="panel"><h2>风险与机器研判摘要</h2>{requiresDisposal ? <><p>当前生效风险：<RiskTag level={effectiveCurrentRisk} /></p><p>潜在生效风险：<RiskTag level={effectivePotentialRisk} /></p><p>风险依据：{latestReview ? '人工复核结论' : riskSourceLabel}</p><p>代表内容置信度：{workflow?.risk.confidence ?? event.machineAnalysisSummary.confidence ?? '暂无数据'}</p></> : <p className="muted">正向 / 非处置事件，不进入风险处置，不展示风险等级。</p>}<p>已完成大模型内容研判：{event.machineAnalysisSummary.successfulContentCount} 条</p><p className="muted">覆盖相关性、情绪、业务分类、风险及证据识别</p><small>机器研判提示：{machineHint}</small></article><article className="panel"><h2>代表内容</h2><p><strong><Link to={`/opinions/${event.representativeContent.contentId}`}>#{event.representativeContent.contentId} {event.representativeContent.title ?? '暂无标题'}</Link></strong></p><p>{event.representativeContent.textSummary}</p><small>{platformLabel(event.representativeContent.platformCode)} · {formatTime(event.representativeContent.publishedAt)}</small></article></section>
    {workflow && <section id="demo-workflow" className="panel review-panel">
      <div className="review-panel-header">
        <div><h2>处置闭环 <span className="tag status-tag">{codeLabel(workflow.workflowStatus)}</span></h2><p className="muted">当前为演示环境；人工复核会作为后续路由、工单和处置建议的优先依据。</p></div>
        <div className="review-model-risk-summary" aria-label="模型风险结果">
          <span>模型研判当前风险 <RiskTag level={modelCurrentRisk} /></span>
          <span>模型预测潜在风险 <RiskTag level={modelPotentialRisk} /></span>
        </div>
      </div>
      {actionError && <p className="form-message">{actionError}</p>}
      <div className="review-grid">
        <fieldset disabled={!canReview}>
          <legend>人工复核与风险调整</legend>
          <p className="risk-select-note">不手动选择时，将沿用模型风险结果；手动调整后，提交结果将作为事件当前生效风险。</p>
          <div className="review-select-row">
            <label>当前风险<select value={reviewCurrentValue} onChange={e => setReviewCurrent(e.target.value === reviewSelectUnset ? modelCurrentRisk : e.target.value)}>
              <option value={reviewSelectUnset}>沿用模型结果（{codeLabel(modelCurrentRisk)}）</option>
              {riskOptions.map(value => <option key={value} value={value}>{codeLabel(value)}</option>)}
            </select></label>
            <label>潜在风险<select value={reviewPotentialValue} onChange={e => setReviewPotential(e.target.value === reviewSelectUnset ? modelPotentialRisk : e.target.value)}>
              <option value={reviewSelectUnset}>沿用模型结果（{codeLabel(modelPotentialRisk)}）</option>
              {riskOptions.map(value => <option key={value} value={value}>{codeLabel(value)}</option>)}
            </select></label>
          </div>
          <p className="muted">将提交为：当前 {codeLabel(selectedCurrentRisk)} / 潜在 {codeLabel(selectedPotentialRisk)}</p>
          {canReview ? <><textarea placeholder="填写复核意见（可选）" value={reviewComment} onChange={e => setReviewComment(e.target.value)} /><button className="primary-action" disabled={actionBusy} onClick={() => void submitReview()}>{actionBusy ? '正在提交…' : '提交并应用到事件风险'}</button></> : <p className="muted">{demoActionDeniedText('SUBMIT_REVIEW')}</p>}
        </fieldset>
        <div className="review-action-card">
          <p><strong>最新复核：</strong>{latestReview ? `${codeLabel(latestReview.reviewDecision)} · ${operatorLabel(latestReview.reviewer)}` : '暂无人工复核'}</p>
          {latestReview && <small>复核风险：当前 {codeLabel(effectiveCurrentRisk)}，潜在 {codeLabel(effectivePotentialRisk)}</small>}
          <p className="muted">提交后，页面上方“当前生效风险”和后续处置建议会优先使用人工复核结论。</p>
        </div>
      </div>
      <div className="compact-form"><h3>部门路由</h3>{canRoute ? <div className="action-row"><button disabled={actionBusy} onClick={() => void action(async () => { const result = await demoWorkflowApi.recommend(eventId,{}); setRecommendation(result); setRoutePrimary(result.recommendedPrimaryDepartmentCode ?? result.finalPrimaryDepartment?.code ?? ''); setRouteAssist((result.recommendedAssistDepartmentCodes ?? result.finalAssistDepartments?.map(item => item.code) ?? []).join(',')); })}>生成部门建议</button>{recommendation && <button disabled={actionBusy || !routePrimary} onClick={() => void action(() => demoWorkflowApi.confirm(eventId,{ finalPrimaryDepartment: routePrimary, finalAssistDepartments: routeAssist.split(',').map(v => v.trim()).filter(Boolean) }))}>确认路由</button>}</div> : <p className="muted">{demoActionDeniedText('CONFIRM_ROUTING')}</p>}{(recommendation ?? workflow.latestRouting) && <RoutePreview route={recommendation ?? workflow.latestRouting!} routePrimary={routePrimary || workflow.latestRouting?.finalPrimaryDepartment?.code || ''} routeAssist={routeAssist || (workflow.latestRouting?.finalAssistDepartments ?? []).map(item => item.code).join(',')} onPrimary={setRoutePrimary} onAssist={setRouteAssist} editable={canRoute} />}</div>
      <div className="compact-form"><h3>工单处理</h3>{(workflow.workOrders ?? []).length === 0 ? (canCreateWorkOrder ? <button disabled={actionBusy || !workflow.latestRouting} onClick={() => void action(() => demoWorkflowApi.createWorkOrder(eventId,{}))}>创建工单</button> : <p className="muted">{demoActionDeniedText('CREATE_WORK_ORDER')}</p>) : <WorkOrderActions workOrder={(workflow.workOrders ?? [])[0]} busy={actionBusy} feedback={feedback} onFeedback={setFeedback} onAction={action} canHandle={canUseDemoAction(user, 'HANDLE_WORK_ORDER')} />}</div>
      <div className="compact-form"><h3>观察与结案</h3>{canObserve ? <><textarea placeholder="观察/结案说明" value={observation} onChange={e => setObservation(e.target.value)} /><div className="action-row"><button disabled={actionBusy} onClick={() => void action(() => demoWorkflowApi.observe(eventId,{ observationComment: observation }))}>进入观察</button><button disabled={actionBusy} onClick={() => void action(() => demoWorkflowApi.close(eventId,{ observationComment: observation }))}>关闭事件</button><button className="secondary-button" disabled={actionBusy} onClick={() => void action(() => demoWorkflowApi.reopen(eventId,{ observationComment: observation }))}>重新开启</button></div></> : <p className="muted">{demoActionDeniedText('OBSERVE_EVENT')}</p>}</div>
      <div className="compact-form"><h3>操作时间线</h3>{timeline.length === 0 ? <p className="muted">尚未有操作记录。</p> : <ul className="timeline">{timeline.map(item => <li key={item.public_id}><strong>{timelineSummaryLabel(item.operation_summary)}</strong><small>{timelineOperationLabel(item.operation_type)} · {operatorLabel(item.operator)} · {formatTime(item.created_at)}</small></li>)}</ul>}</div>
    </section>}
    <section className="panel"><h2>知识辅助</h2><p className="muted">检索模式：{knowledge.retrievalMode ?? '加载中'}{knowledge.fallbackUsed ? '（向量不可用，已降级为 MySQL 规则检索）' : ''}。推荐仅用于人工处置计划草稿，不会自动创建或执行工单。</p><div className="two-column"><div><h3>推荐历史案例</h3>{knowledge.cases.length ? knowledge.cases.map(item => <p key={item.caseId}><Link to={`/cases/${item.caseId}`}>{item.title}</Link><small>语义 {item.vectorScore ?? '暂无'} · 规则 {item.ruleScore ?? item.score ?? '暂无'} · {(item.matchReasons ?? []).join('、')}</small></p>) : <p className="muted">暂无匹配案例</p>}</div><div><h3>当前有效 SOP</h3>{knowledge.sops.length ? knowledge.sops.map(item => <p key={item.sopId}><Link to={`/sops/${item.sopId}`}>{item.sopName}</Link><small>语义 {item.vectorScore ?? '暂无'} · 规则 {item.ruleScore ?? item.score ?? '暂无'} · {(item.matchReasons ?? []).join('、')}</small></p>) : <p className="muted">暂无匹配 SOP</p>}</div></div></section>
    <MultiAgentCard eventId={eventId} />
    <HandlingRecommendationCard eventId={eventId} />
    <section className="panel related-summary"><h2>相关转发及讨论</h2><p>除核心舆情外，系统还识别到 {relatedDiscussionCount} 条转发传播或衍生讨论，整体覆盖 {allRelatedPlatformCount} 个平台、{allRelatedPublisherCount} 个发布者账号。</p><p className="muted">当前列表先展示核心舆情，相关转发及讨论用于辅助判断传播范围。</p></section>
    <section className="panel table-panel"><div className="section-heading"><div><h2>核心舆情</h2><p className="muted">展示构成事件的核心舆情；点击内容可查看原文、发布者、评论和机器研判。</p></div><div className="inline-controls"><select value={sortBy} onChange={(item) => updateSort(item.target.value as EventContentSortField, sortDirection)}>{contentSorts.map((value) => <option key={value} value={value}>{eventContentSortFieldLabel(value)}</option>)}</select><select value={sortDirection} onChange={(item) => updateSort(sortBy, item.target.value as SortDirection)}><option value="ASC">升序</option><option value="DESC">降序</option></select></div></div><table><thead><tr><th>内容</th><th>平台 / 发布者</th><th>互动指标</th><th>最新研判</th><th>风险 / 分类</th><th>归因说明</th></tr></thead><tbody>{contents.items.map((content) => { const aggregationReasons = content.aggregationReasons ?? []; return <tr key={content.contentId}><td><strong><Link to={`/opinions/${content.contentId}`}>#{content.contentId} {content.title ?? '暂无标题'}</Link></strong><small>{content.textSummary}</small></td><td>{platformLabel(content.platformCode)}<small>{content.publisher.name ?? '暂无数据'} · {content.publisher.type ?? '暂无数据'}</small></td><td>赞 {nullable(content.likeCount)} / 藏 {nullable(content.favoriteCount)} / 评 {nullable(content.commentCount)} / 转 {nullable(content.repostCount)}</td><td>{content.latestAnalysis ? <><strong>大模型研判</strong><small>{codeLabel(content.latestAnalysis.sentimentCode)} · 置信度 {nullable(content.latestAnalysis.confidence)}</small></> : '暂无有效大模型研判'}</td><td>{riskPair(content.currentRiskLevel, content.potentialRiskLevel)}<small>业务类型：{contentBusinessCategoryLabel(content, event)}<br />业务问题：{contentIssueLabel(content, event)}</small></td><td><strong>核心舆情</strong><small>系统判定为本事件核心内容{aggregationReasons.length ? <><br />{aggregationReasons.map(codeLabel).join('、')}</> : null}</small></td></tr>; })}</tbody></table><MemberPagination pageNo={contents.page.pageNo} totalPages={contents.page.totalPages} onChange={setPageNo} /></section>
  </main>;
}

const nullable = (value: number | null) => value ?? '暂无数据';
const riskOptions: RiskLevelCode[] = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];
const formatTime = (value: string) => new Date(value).toLocaleString('zh-CN');
const riskPair = (current: EventContent['currentRiskLevel'], potential: EventContent['potentialRiskLevel']) => current && potential ? <><RiskTag level={current} /> / <RiskTag level={potential} /></> : '暂无数据';
const contentBusinessCategoryLabel = (content: EventContent, event: EventQueryDetail) => content.businessCategoryCode ? businessCategoryDisplayLabel(content.businessCategoryCode) : event.businessCategoryName ?? businessCategoryDisplayLabel(event.businessCategoryCode);
const contentIssueLabel = (content: EventContent, event: EventQueryDetail) => issueDisplayLabel(content.issueCode ?? event.issueCode);
function RoutePreview({ route, routePrimary, routeAssist, onPrimary, onAssist, editable }: { route: DemoRouting; routePrimary: string; routeAssist: string; onPrimary: (value: string) => void; onAssist: (value: string) => void; editable: boolean }) {
  const selectedAssist = routeAssist.split(',').map(value => value.trim()).filter(Boolean);
  const routeReasons = route.routeReasons ?? [];
  const recommendedAssistDepartments = route.recommendedAssistDepartments ?? [];
  const reviewReasonText = routeReasons.map(item => routeReasonDetail(item.detail)).join('；');
  const toggleAssist = (code: string) => {
    const next = selectedAssist.includes(code) ? selectedAssist.filter(value => value !== code) : [...selectedAssist, code];
    onAssist(next.filter(value => value !== routePrimary).join(','));
  };
  return <div className="route-preview">
    <p>建议主责：{route.recommendedPrimaryDepartment?.name ?? '未匹配到主责部门，需人工选择'} · 协同：{recommendedAssistDepartments.map(item => item.name).join('、') || '无'}</p>
    {route.manualReviewRequired && <p className="form-message route-review-message">该路由需要人工确认后才能创建工单。{reviewReasonText && <span className="route-reason-help" tabIndex={0} role="img" aria-label={`需要人工确认的原因：${reviewReasonText}`} data-tooltip={reviewReasonText}>?</span>}</p>}
    <label>最终主责部门<select disabled={!editable} value={routePrimary} onChange={event => onPrimary(event.target.value)}>
      <option value="">请选择主责部门</option>
      {departmentOptions.map(option => <option key={option.code} value={option.code}>{option.name}</option>)}
    </select></label>
    <fieldset className="assist-department-options"><legend>协同部门</legend>
      {departmentOptions.filter(option => option.code !== routePrimary).map(option => <label key={option.code}><input type="checkbox" disabled={!editable} checked={selectedAssist.includes(option.code)} onChange={() => toggleAssist(option.code)} /> {option.name}</label>)}
    </fieldset>
  </div>;
}
function WorkOrderActions({ workOrder, busy, feedback, onFeedback, onAction, canHandle }: { workOrder: DemoWorkflow['workOrders'][number]; busy: boolean; feedback: string; onFeedback: (value: string) => void; onAction: (task: () => Promise<unknown>) => Promise<void>; canHandle: boolean }) {
  return <div><p><strong>{workOrder.workOrderId}</strong> · {workOrder.title}</p><p>状态：<span className="tag status-tag">{codeLabel(workOrder.status)}</span> · 主责：{departmentLabel(workOrder.primaryDepartment)}</p>{!canHandle && <p className="muted">{demoActionDeniedText('HANDLE_WORK_ORDER')}</p>}{canHandle && workOrder.status === 'CREATED' && <button disabled={busy} onClick={() => void onAction(() => demoWorkflowApi.accept(workOrder.workOrderId))}>接单</button>}{canHandle && workOrder.status === 'ACCEPTED' && <button disabled={busy} onClick={() => void onAction(() => demoWorkflowApi.start(workOrder.workOrderId))}>开始处理</button>}{canHandle && workOrder.status === 'PROCESSING' && <><textarea placeholder="处理措施与结果" value={feedback} onChange={e => onFeedback(e.target.value)} /><div className="action-row"><button disabled={busy} onClick={() => void onAction(() => demoWorkflowApi.feedback(workOrder.workOrderId,{ handlingResult: feedback, actionTaken: feedback }))}>提交阶段反馈</button><button disabled={busy} onClick={() => void onAction(() => demoWorkflowApi.complete(workOrder.workOrderId))}>申请完成工单</button></div></>}{workOrder.status === 'COMPLETED' && <p className="muted">工单已完成，可进入观察状态。</p>}</div>;
}
function HandlingRecommendationCard({ eventId }: { eventId: string }) {
  const { user } = useIdentity();
  const canGenerate = canUseDemoAction(user, 'GENERATE_HANDLING_RECOMMENDATION');
  const [value,setValue]=useState<HandlingRecommendation>();
  const [selected,setSelected]=useState<number[]>([]);
  const [responseDraft,setResponseDraft]=useState(false);
  const [message,setMessage]=useState('');
  const [planDraftId,setPlanDraftId]=useState<string | null>(null);
  const [copyMessage,setCopyMessage]=useState('');
  const load=()=>void fastTrackApi.latestHandlingRecommendation(eventId).then(v=>{const actions = v.recommendedActions ?? []; setValue(v);setSelected(actions.map(a=>a.order));setPlanDraftId(v.planDraftId??null);setMessage('');setCopyMessage('');}).catch(()=>setValue(undefined));
  useEffect(load,[eventId]);
  const generate=()=>void fastTrackApi.generateHandlingRecommendation(eventId,{includeResponseDraft:responseDraft}).then(v=>{const actions = v.recommendedActions ?? []; setValue(v);setSelected(actions.map(a=>a.order));setPlanDraftId(v.planDraftId??null);setCopyMessage('');setMessage(v.responseDraft?'处置建议和待审核回复草稿已生成；回复草稿随本次建议保存，可复制后进入人工审核。':'处置建议已生成，请勾选需要采用的步骤后生成工单处理草稿。');}).catch(e=>setMessage(e instanceof Error?e.message:'生成失败'));
  const adopt=()=>{if(!value)return;void fastTrackApi.adoptHandlingRecommendation(value.recommendationId,{selectedActionOrders:selected,adoptionMode:'COPY_TO_WORK_ORDER_DRAFT'}).then(v=>{setValue(v);setPlanDraftId(v.planDraftId??null);setCopyMessage('');setMessage(v.planDraftId?'工单处理草稿已生成，可进入草稿详情查看和复制步骤。':'已记录本次采用结果。');}).catch(e=>setMessage(e instanceof Error?e.message:'生成草稿失败'));};
  const toggle=(order:number)=>setSelected(current=>current.includes(order)?current.filter(v=>v!==order):[...current,order]);
  const selectAll=()=>value&&setSelected((value.recommendedActions ?? []).map(action=>action.order));
  const clearSelected=()=>setSelected([]);
  const recommendedActions=value?.recommendedActions ?? [];
  const caseReferences=value?.caseReferences ?? [];
  const sopReferences=value?.sopReferences ?? [];
  const warnings=value?.warnings ?? [];
  const observationPlan=value?.observationPlan;
  const selectedActions=recommendedActions.filter(action=>selected.includes(action.order));
  const copySelected=()=>{const text=selectedActions.map(action=>`${action.order}. ${action.actionName}\n执行部门：${departmentLabel(action.executorDepartmentCode)}\n时限：${action.deadlineMinutes} 分钟\n措施：${action.description}\n证据：${(action.requiredEvidence ?? []).join('、') || '暂无'}\n原因：${action.rationale}`).join('\n\n');if(!text){setCopyMessage('请先选择至少一个步骤。');return;}void navigator.clipboard?.writeText(text).then(()=>setCopyMessage('已复制选中步骤文本。')).catch(()=>setCopyMessage('当前浏览器不允许写入剪贴板，请手动选中复制。'));};
  const copyReplyDraft=()=>{if(!value?.responseDraft){setCopyMessage('当前建议没有生成回复草稿。');return;}void navigator.clipboard?.writeText(`${value.responseDraft.title}\n\n${value.responseDraft.content}\n\n${value.responseDraft.disclaimer}`).then(()=>setCopyMessage('已复制回复草稿，请粘贴到正式渠道并完成人工审核。')).catch(()=>setCopyMessage('当前浏览器不允许写入剪贴板，请手动选中回复草稿复制。'));};
  return <section className="panel handling-recommendation-panel">
    <div className="section-heading">
      <div><p className="eyebrow">AI处置建议</p><h2>处置计划草稿</h2><p className="muted">生成的是人工可采纳的草稿，不会自动创建正式工单、联系客户或对外发布。</p></div>
      <div className="action-row">{canGenerate ? <><label><input type="checkbox" checked={responseDraft} onChange={e=>setResponseDraft(e.target.checked)}/> 同时生成回复草稿</label><button onClick={generate}>{value?'重新生成建议':'生成处置建议'}</button></> : <p className="muted">当前岗位可查看已生成建议，但不能手动生成或采纳草稿。</p>}</div>
    </div>
    {message&&<p className="form-message">{message}</p>}
    {!value?<p className="muted">尚未生成处置建议。事件负责人或相关处置部门可点击右侧按钮生成。</p>:<>
      <div className="detail-meta"><span>建议编号：{value.recommendationId}</span><span>紧急程度：{codeLabel(value.urgency)}</span><span>生成方式：{codeLabel(value.generationMode)}</span><span>置信度：{value.confidence??'暂无'}</span><span>{value.provisional?'工程验证 / 待确认':'可供人工确认'}</span></div>
      <p className="muted">检索方式：{value.retrievalMode?codeLabel(value.retrievalMode):'暂无'} · {value.manualReviewRequired?'必须人工复核':'仍需人工确认'}</p>
      {warnings.map(item=><p className="muted" key={item}>⚠ {translateAgentText(item)}</p>)}

      <div className="section-heading">
        <div><h3>选择要生成草稿的步骤</h3><p className="muted">已选择 {selected.length} / {recommendedActions.length} 步。只会写入人工草稿，仍需人工在工单中确认。</p></div>
        <div className="action-row"><button type="button" className="secondary-button" onClick={selectAll}>全选</button><button type="button" className="secondary-button" onClick={clearSelected}>清空</button></div>
      </div>
      <div className="timeline">{recommendedActions.length ? recommendedActions.map(action=><div key={action.order}><label><input type="checkbox" checked={selected.includes(action.order)} onChange={()=>toggle(action.order)}/> <strong>{action.order}. {action.actionName}</strong></label><small>{departmentLabel(action.executorDepartmentCode)} · {action.deadlineMinutes} 分钟 · {action.approvalRequired?'需审批':'无需额外审批'}<br/>{action.description}<br/>证据：{(action.requiredEvidence ?? []).join('、') || '暂无'} · 原因：{translateAgentText(action.rationale)}</small></div>) : <p className="muted">本次建议暂未返回可采纳步骤。</p>}</div>
      <div className="action-row">{canGenerate ? <><button disabled={selected.length===0} onClick={adopt}>{planDraftId?'重新生成工单草稿':'生成工单处理草稿'}</button><button type="button" className="secondary-button" disabled={selected.length===0} onClick={copySelected}>复制步骤文本</button></> : <p className="muted">当前岗位仅查看建议，采纳为草稿需事件负责人或相关处置部门。</p>}</div>
      {planDraftId&&<div className="draft-result-card"><strong>工单处理草稿已保存：{planDraftId}</strong><p>草稿存放在工单处理草稿库，可作为人工填写工单处理措施的依据，不会自动创建或推进正式工单。</p><div className="action-row"><Link className="secondary-link-button" to={`/handling-plan-drafts/${planDraftId}`}>查看草稿详情</Link><Link className="secondary-link-button" to="/work-orders">查看工单中心</Link></div></div>}
      {copyMessage&&<p className="form-message">{copyMessage}</p>}

      <div className="two-column"><div><h3>历史案例依据</h3>{caseReferences.length?caseReferences.map(item=><p key={item.caseId}><Link to={`/cases/${item.caseId}`}>{item.caseId} · {item.title}</Link><small>{(item.matchReasons ?? []).map(translateAgentText).join('、') || '暂无匹配原因'}</small></p>):<p className="muted">暂无匹配案例。</p>}</div><div><h3>当前有效 SOP</h3>{sopReferences.length?sopReferences.map(item=><p key={item.sopId}><Link to={`/sops/${item.sopId}`}>{item.sopId} · {item.sopName}</Link><small>{(item.matchReasons ?? []).map(translateAgentText).join('、') || '暂无匹配原因'}</small></p>):<p className="muted">暂无匹配 SOP。</p>}</div></div>
      <h3>观察建议</h3>{observationPlan ? <p>{observationPlan.recommendedObservationHours} 小时；指标：{(observationPlan.monitoringIndicators ?? []).join('、') || '暂无'}；升级条件：{(observationPlan.escalationConditions ?? []).map(translateAgentText).join('、') || '暂无'}</p> : <p className="muted">暂无观察建议。</p>}
      {value.responseDraft&&<div className="assistant-empty response-draft-card"><h3>回复草稿（待人工审核）</h3><p>{value.responseDraft.content}</p><small>{value.responseDraft.disclaimer}</small><button type="button" className="secondary-button" onClick={copyReplyDraft}>复制回复草稿</button></div>}
    </>}
  </section>;
}
function MultiAgentCard({ eventId }: { eventId:string }) {
  const { user } = useIdentity();
  const canRun = canUseDemoAction(user, 'RUN_MULTI_AGENT');
  const [value,setValue]=useState<MultiAgentAssessment>();const [busy,setBusy]=useState(false);const [message,setMessage]=useState('');
  const load=()=>void fastTrackApi.latestMultiAgent(eventId).then(setValue).catch(()=>setValue(undefined));
  useEffect(load,[eventId]);
  const run=()=>{if(!canRun){setMessage(demoActionDeniedText('RUN_MULTI_AGENT'));return;}if(!window.confirm('将调用已配置的模型 Provider，可能产生费用。是否继续？'))return;setBusy(true);setMessage('');void fastTrackApi.assessMultiAgent(eventId,{forceRegenerate:true,includeResponseDraft:true,executionMode:'MODEL_PREFERRED'}).then(v=>{setValue(v);setMessage('多 Agent 研判已完成；结果仅辅助人工判断。');}).catch(e=>setMessage(e instanceof Error?e.message:'研判失败')).finally(()=>setBusy(false));};
  const agentResults = value?.agentResults ?? [];
  const unified = value?.unifiedAssessment ?? { currentRiskLevel: null, potentialRiskLevel: null, trend: null, appealSummary: null, issueCode: null, primaryDepartment: null, recommendedNextAction: null };
  const knowledgeReferences = value?.knowledgeReferences ?? { cases: [], sops: [], retrievalMode: null };
  return <section className="panel"><div className="section-heading"><div><p className="eyebrow">多Agent研判</p><h2>情感 → 诉求 → 风险 → 处置建议</h2><p className="muted">事件入场后系统会自动预研判；结果只辅助人工判断，不自动修改风险、路由或工单。</p></div><div className="action-row">{canRun ? <button disabled={busy} onClick={run}>重新研判</button> : <p className="muted">系统入场预研判自动展示；当前岗位仅可查看。</p>}</div></div>{message&&<p className="form-message">{message}</p>}{!value?<p className="muted">系统多 Agent 预研判正在生成或尚未完成；请稍后刷新页面。</p>:<><p><strong>{value.assessmentId}</strong> · 综合置信度 {value.overallConfidence ?? '暂无'} · {value.provisional?'模型辅助/待人工确认':'待人工确认'} · {value.startedAt?formatTime(value.startedAt):'暂无执行时间'}</p><div className="two-column">{agentResults.map(agent=><article className="panel" key={agent.runId}><h3>{agentLabel(agent.agentKey)}</h3><p><span className="tag status-tag">{agentSourceLabel(agent.generationMode)}</span> · 耗时 {agent.latencyMs ?? '暂无'}ms · 置信度 {agent.confidence??'暂无'}</p><p>{agentSummary(agent)}</p><AgentOutput output={agent.output ?? {}} />{agent.generationMode!=='MODEL'&&<small>该项使用安全模板补齐，需人工确认。</small>}{(agent.warnings ?? []).map(w=><small key={w}>⚠ {translateAgentText(w)}</small>)}</article>)}</div><article className="panel"><h3>统一研判摘要</h3><p>当前/潜在风险：{riskDisplay(unified.currentRiskLevel)} / {riskDisplay(unified.potentialRiskLevel)} · 趋势：{unified.trend ? codeLabel(unified.trend) : '暂无'}</p><p>核心诉求：{unified.appealSummary??'暂无'} · 事件分类：{issueDisplayLabel(unified.issueCode)}</p><p>主责部门：{departmentLabel(unified.primaryDepartment ?? '')} · 下一步：{translateAgentText(unified.recommendedNextAction??'暂无')}</p><p>知识：历史案例 {(knowledgeReferences.cases ?? []).length} 条 / 标准操作流程 {(knowledgeReferences.sops ?? []).length} 条 · {knowledgeReferences.retrievalMode ? codeLabel(knowledgeReferences.retrievalMode) : '暂无'}</p></article></>}</section>;
}
function AgentOutput({ output }: { output:Record<string,unknown> }) { const fields:[string,string][]=[['整体情绪','overallSentiment'],['表达立场','stance'],['主要情绪','dominantEmotion'],['情绪强度','emotionIntensity'],['是否升温','isEscalating'],['核心诉求','coreAppeal'],['业务分类','businessCategoryCode'],['事件分类','issueCode'],['影响范围','affectedScope'],['当前语义风险','semanticCurrentRiskLevel'],['潜在语义风险','semanticPotentialRiskLevel'],['是否需要人工复核','manualReviewRequired']];const values=fields.filter(([,key])=>output[key]!==undefined&&output[key]!==null);return <div>{values.map(([label,key])=><p key={key}><small>{label}：{agentFieldValue(key,output[key])}</small></p>)}</div>; }
const agentLabel=(key:string)=>key==='emotion-analysis-agent-v1'?'情感研判':key==='appeal-extraction-agent-v1'?'诉求提取':key==='risk-identification-agent-v1'?'风险识别':'处置建议';
const agentSourceLabel=(mode:string)=>mode==='MODEL'?'模型生成':mode==='RULE_ONLY'?'规则生成':'安全模板';
const riskDisplay = (value: string | null | undefined) => value ? codeLabel(value) : '暂无';
function routeReasonDetail(value: string) {
  return value
    .replace(/未找到启用的演示映射/g, '未找到启用的业务问题映射')
    .replace(/Demo\s*映射：/g, '业务问题映射：')
    .replace(/HIGH\/CRITICAL/g, '高风险/重大风险')
    .replace(/KOL/g, '重点账号')
    .replace(/Demo|演示/g, '')
    .trim();
}
function agentFieldValue(key: string, value: unknown): string {
  if (value === true || value === false) return String(value);
  if (value == null) return '暂无';
  if (key === 'issueCode') return issueDisplayLabel(String(value));
  if (key === 'businessCategoryCode') return businessCategoryDisplayLabel(String(value));
  if (key.toLowerCase().includes('department')) return departmentLabel(String(value));
  if (Array.isArray(value)) return value.map(item => agentFieldValue(key, item)).join('、') || '暂无';
  if (typeof value === 'number') return String(value);
  return codeLabel(String(value));
}
function agentSummary(agent: MultiAgentRun) {
  if (agent.summary?.trim()) return translateAgentText(agent.summary.trim());
  const output = agent.output;
  if (agent.agentKey === 'emotion-analysis-agent-v1') {
    return `整体情绪为${agentFieldValue('overallSentiment', output.overallSentiment)}，主要情绪为${agentFieldValue('dominantEmotion', output.dominantEmotion)}，表达立场为${agentFieldValue('stance', output.stance)}。`;
  }
  if (agent.agentKey === 'risk-identification-agent-v1') {
    return `当前语义风险为${agentFieldValue('semanticCurrentRiskLevel', output.semanticCurrentRiskLevel)}，潜在语义风险为${agentFieldValue('semanticPotentialRiskLevel', output.semanticPotentialRiskLevel)}，是否需要人工复核：${agentFieldValue('manualReviewRequired', output.manualReviewRequired)}。`;
  }
  if (agent.agentKey === 'handling-recommendation-agent-v1') {
    return `处置建议已生成，是否需要人工复核：${agentFieldValue('manualReviewRequired', output.manualReviewRequired)}。`;
  }
  return '已完成结构化研判，关键结果如下。';
}
function translateAgentText(value: string) {
  return value.replace(/\b(LOW|MEDIUM|HIGH|CRITICAL|NEGATIVE|POSITIVE|NEUTRAL|MIXED|UNKNOWN|CONCERN|QUESTION|COMPLAINT|ANGER|CALM|RISING|STABLE|FALLING|MODEL|FALLBACK_TEMPLATE|RULE_ONLY)\b/g, (code) => codeLabel(code));
}
function timelineSummaryLabel(value: string) {
  return translateAgentText(value)
    .replace(/AI处置建议/g, '智能处置建议')
    .replace(/[（(]\s*模板降级\s*[）)]/g, '（安全模板生成）')
    .replace(/[（(]\s*FALLBACK_TEMPLATE\s*[）)]/g, '（安全模板生成）')
    .replace(/Demo\/模拟映射|Demo|模拟/g, '')
    .trim();
}
function timelineOperationLabel(value: string) {
  return ({
    HANDLING_RECOMMENDATION_FALLBACK_TEMPLATE: '生成处置建议',
    HANDLING_RECOMMENDATION_GENERATED: '生成处置建议',
    HANDLING_RECOMMENDATION_ADOPTED: '采纳处置建议',
    WORK_ORDER_COMPLETED: '完成工单',
    WORK_ORDER_FEEDBACK: '提交处理反馈',
    EVENT_PROCESSING: '进入处理',
    WORK_ORDER_ACCEPTED: '接单',
    WORK_ORDER_STARTED: '开始处理',
    WORK_ORDER_CREATED: '创建工单',
    WORK_ORDER_CANCEL_REQUESTED: '提交取消申请',
    WORK_ORDER_CANCEL_CONFIRMED: '确认取消',
    WORK_ORDER_CANCEL_REJECTED: '驳回取消申请',
    ROUTING_RECOMMENDED: '生成部门建议',
    ROUTING_CONFIRMED: '确认部门路由',
    MANUAL_REVIEW_SUBMITTED: '提交人工复核',
    EVENT_OBSERVING: '进入观察',
    EVENT_CLOSED: '关闭事件',
    EVENT_REOPENED: '重新开启事件',
  } as Record<string, string>)[value] ?? codeLabel(value);
}
function operatorLabel(value: string) {
  return ({
    DEMO_HANDLER: '部门经办人员',
    DEMO_RECOMMENDATION_OPERATOR: '处置建议操作人',
    SYSTEM_AUTO_AGENT: '系统自动研判',
    DEMO_OPINION_ANALYST: '舆情管理人员',
    DEMO_RISK_REVIEWER: '风险复核人员',
    opinion_analyst: '舆情管理人员',
  } as Record<string, string>)[value] ?? value;
}
function MemberPagination({ pageNo, totalPages, onChange }: { pageNo: number; totalPages: number; onChange: (value: number) => void }) {
  if (totalPages <= 1) return null;
  return <div className="pagination"><button disabled={pageNo <= 1} onClick={() => onChange(pageNo - 1)}>上一页</button><span>第 {pageNo} / {totalPages} 页</span><button disabled={pageNo >= totalPages} onClick={() => onChange(pageNo + 1)}>下一页</button></div>;
}
