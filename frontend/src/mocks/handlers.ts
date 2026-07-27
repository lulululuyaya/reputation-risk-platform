import { http, HttpResponse } from 'msw';
import type { AllowedAction, EventQueryDetail, WorkOrder, WorkOrderFeedbackRequest, WorkOrderRejectionRequest } from '../api/contract';
import type { OpinionDetail } from '../api/opinions';
import type { AssistantChatResponse } from '../api/assistant';
import type { EventTrendPrediction, EventTrendTimeline } from '../api/events';
import { eventContents, eventDetails, setWorkOrderActions, workOrders } from './data';
import { getActiveMockPersona, type MockPersona } from './identity';

const now = '2026-07-21T10:20:00.000+08:00';
const envelope = <T,>(data: T) => ({ code: 'SUCCESS' as const, message: 'OK', traceId: 'trc-mock-20260721', timestamp: now, data });
type MockErrorCode = 'VALIDATION_ERROR' | 'ACCESS_DENIED' | 'RESOURCE_NOT_FOUND' | 'VERSION_CONFLICT' | 'STATE_TRANSITION_NOT_ALLOWED';
const error = (code: MockErrorCode, message: string, status: number) => HttpResponse.json({ code, message, traceId: `trc-mock-${status}`, timestamp: now, details: [] }, { status });
const forbidden = () => error('ACCESS_DENIED', '该资源不在当前数据范围内。', 403);
const notFound = () => error('RESOURCE_NOT_FOUND', '未找到资源。', 404);
const versionConflict = () => error('VERSION_CONFLICT', '数据已更新，请刷新后重新操作。', 409);
const stateDenied = () => error('STATE_TRANSITION_NOT_ALLOWED', '当前资源状态不允许执行该操作。', 409);

function deepCopy<T>(value: T): T { return JSON.parse(JSON.stringify(value)) as T; }
const trendDirections: EventTrendPrediction['trendDirection'][] = ['RAPID_RISING', 'SLOW_RISING', 'STABLE', 'DECREASING', 'REBOUNDING'];
function deterministicTrend(eventId: string): { timeline: EventTrendTimeline; prediction: EventTrendPrediction } {
  const index = Math.max(0, eventDetails.findIndex((item) => item.eventId === eventId));
  const direction = trendDirections[index % trendDirections.length];
  let likeCount = 80 + index * 13; let commentCount = 20 + index * 4; let shareCount = 8 + index * 2; let viewCount = 1800 + index * 220;
  const points = Array.from({ length: 60 }, (_, hour) => {
    const phase = direction === 'RAPID_RISING' ? 3 + Math.pow(1.065, hour)
      : direction === 'SLOW_RISING' ? 5 + hour * .12
        : direction === 'STABLE' ? 7 + Math.sin(hour / 3) * .3
          : direction === 'DECREASING' ? 2 + 16 * Math.exp(-hour / 16)
            : hour < 30 ? 3 + 14 * Math.exp(-hour / 10) : 3 + Math.pow(1.06, hour - 29);
    likeCount += Math.max(1, Math.round(phase)); commentCount += Math.max(1, Math.round(phase * .38)); shareCount += Math.max(0, Math.round(phase * .2)); viewCount += Math.round(phase * 16);
    return { time: new Date(Date.UTC(2026, 6, 19, 0, 0, 0) + hour * 3_600_000).toISOString(), likeCount, commentCount, shareCount, viewCount, contentCount: 3 + Math.floor(hour / 18), newContentCount: hour % 18 === 0 ? 1 : 0, platformCount: hour < 20 ? 1 : 2, negativeRatio: Math.min(.86, .42 + hour * .003), mediaCount: hour < 32 ? 0 : 1, kolCount: hour < 42 ? 0 : 1 };
  });
  const dataStartTime = points[0].time; const dataEndTime = points.at(-1)!.time;
  const probability = direction === 'RAPID_RISING' ? .86 : direction === 'REBOUNDING' ? .74 : direction === 'SLOW_RISING' ? .61 : direction === 'STABLE' ? .34 : .18;
  return {
    timeline: { eventCode: eventId, dataStartTime, dataEndTime, lastUpdatedAt: dataEndTime, dataCompleteness: .93, points },
    prediction: { eventCode: eventId, trendDirection: direction, escalationProbability: probability, predictionConfidence: .79, predictionWindowHours: 24, predictedReasons: direction === 'REBOUNDING' ? ['互动增量在回落后连续重新上升', '新增1个传播平台'] : ['最近3小时评论保持连续变化', '时间序列覆盖60个小时'], predictionTime: '2026-07-21T12:15:00.000Z', dataStartTime, dataEndTime, snapshotCount: points.length, ruleVersion: 'trend-rule-mvp-v1', dataCompleteness: .93, insufficientDataReason: null },
  };
}
function relatedDepartmentCodes(event: EventQueryDetail) { return event.primaryDepartment ? [event.primaryDepartment.code] : []; }
export function canViewEvent(persona: MockPersona, event: EventQueryDetail) {
  return persona.currentUser.dataScope.scopeCode === 'GLOBAL' || relatedDepartmentCodes(event).some((code) => persona.currentUser.dataScope.departmentCodes.includes(code));
}
export function canViewWorkOrder(persona: MockPersona, order: WorkOrder) {
  return persona.currentUser.dataScope.scopeCode === 'GLOBAL' || persona.currentUser.dataScope.departmentCodes.includes(order.assigneeDepartment.code);
}
function permittedWorkOrderActions(persona: MockPersona, order: WorkOrder): AllowedAction[] {
  if (!canViewWorkOrder(persona, order)) return [];
  if (persona.personaId === 'OPINION_MANAGER' || persona.personaId === 'MANAGEMENT_SUPERVISOR') return order.allowedActions.filter((item) => item.code === 'VIEW_DETAIL');
  if (persona.personaId === 'DEPARTMENT_HEAD' || persona.personaId === 'FUNCTIONAL_HANDLER' || persona.personaId === 'OPERATING_HANDLER') return order.allowedActions;
  return order.allowedActions.filter((item) => item.code === 'VIEW_DETAIL');
}
function scopedWorkOrder(persona: MockPersona, order: WorkOrder): WorkOrder { const copy = deepCopy(order); copy.allowedActions = deepCopy(permittedWorkOrderActions(persona, order)); return copy; }
function mockWorkflowSummaries(persona: MockPersona) {
  return eventDetails.filter((event) => canViewEvent(persona, event)).map((event) => {
    const workOrder = workOrders.find((item) => item.eventId === event.eventId && canViewWorkOrder(persona, item));
    return { eventId: event.eventId, workflowStatus: event.status, reviewStatus: event.status === 'REVIEW' ? 'PENDING' : null, routingStatus: event.primaryDepartment ? 'CONFIRMED' : null, workOrderStatus: workOrder?.statusCode ?? null, primaryDepartmentCode: event.primaryDepartment?.code ?? workOrder?.assigneeDepartment.code ?? null, observing: event.status === 'OBSERVING', hasKnowledgeCandidate: false };
  });
}
function mockDashboard(persona: MockPersona) {
  const events = eventDetails.filter((event) => canViewEvent(persona, event));
  const visibleWorkOrders = workOrders.filter((item) => canViewWorkOrder(persona, item));
  const countEvents = (predicate: (event: EventQueryDetail) => boolean) => events.filter(predicate).length;
  const countWorkOrders = (status: WorkOrder['statusCode']) => visibleWorkOrders.filter((item) => item.statusCode === status).length;
  return {
    asOfAt: now,
    events: { totalEvents: events.length, reviewPendingEvents: countEvents((event) => event.status === 'REVIEW'), routedEvents: countEvents((event) => event.status === 'ROUTED'), processingEvents: countEvents((event) => event.status === 'PROCESSING'), observingEvents: countEvents((event) => event.status === 'OBSERVING'), closedEvents: countEvents((event) => event.status === 'CLOSED'), reopenedEvents: countEvents((event) => event.status === 'REOPENED') },
    risks: { lowRiskEvents: countEvents((event) => event.currentRiskLevel === 'LOW'), mediumRiskEvents: countEvents((event) => event.currentRiskLevel === 'MEDIUM'), highRiskEvents: countEvents((event) => event.currentRiskLevel === 'HIGH'), criticalRiskEvents: countEvents((event) => event.currentRiskLevel === 'CRITICAL'), provisionalRiskEvents: countEvents((event) => event.riskAssessmentSource !== 'FORMAL_M4') },
    workOrders: { totalWorkOrders: visibleWorkOrders.length, draftWorkOrders: countWorkOrders('DRAFT'), assignedWorkOrders: countWorkOrders('ASSIGNED'), acceptedWorkOrders: countWorkOrders('ACCEPTED'), inProgressWorkOrders: countWorkOrders('IN_PROGRESS'), completedWorkOrders: countWorkOrders('COMPLETED'), rejectedWorkOrders: countWorkOrders('REJECTED'), reroutedWorkOrders: countWorkOrders('REROUTED'), cancelledWorkOrders: countWorkOrders('CANCELLED') },
    knowledge: { knowledgeCandidateCount: 0, pendingReviewKnowledgeCount: 0, approvedKnowledgeCount: 0, publishedCaseCount: 0, publishedSopCount: 0, effectiveSopCount: 0, archivedKnowledgeCount: 0 },
    recentEvents: events.slice(0, 5).map((event) => ({ event_code: event.eventCode, event_title: event.title, current_risk_level: event.currentRiskLevel, potential_risk_level: event.potentialRiskLevel, risk_assessment_source: event.riskAssessmentSource, status_code: event.status, updated_at: event.updatedAt })),
    recentWorkOrders: visibleWorkOrders.slice(0, 5).map((item) => ({ public_id: item.workOrderId, title: item.title, status: item.statusCode, priority: 'MEDIUM', created_at: item.createdAt })),
  };
}
function mockManagementDashboard(persona: MockPersona) {
  const events = eventDetails.filter((event) => canViewEvent(persona, event));
  const visibleWorkOrders = workOrders.filter((item) => canViewWorkOrder(persona, item));
  const bucketStart = new Date(now); bucketStart.setMinutes(0, 0, 0); bucketStart.setHours(bucketStart.getHours() - 23);
  const riskTrend24h = Array.from({ length: 24 }, (_, index) => ({ bucketStart: new Date(bucketStart.getTime() + index * 3600000).toISOString(), highRiskCount: index === 23 ? events.filter((event) => ['HIGH', 'CRITICAL'].includes(event.currentRiskLevel)).length : 0, criticalRiskCount: index === 23 ? events.filter((event) => event.currentRiskLevel === 'CRITICAL').length : 0, potentialCriticalCount: index === 23 ? events.filter((event) => event.potentialRiskLevel === 'CRITICAL').length : 0 }));
  const distribution = (values: string[]) => Object.entries(values.reduce<Record<string, number>>((result, value) => { result[value] = (result[value] ?? 0) + 1; return result; }, {})).map(([name, value]) => ({ name, value }));
  return { generatedAt: now, timeZone: 'Asia/Shanghai', scope: { scopeCode: persona.currentUser.dataScope.scopeCode, departmentCodes: persona.currentUser.dataScope.departmentCodes }, metrics: { totalEvents: events.length, criticalEvents: events.filter((event) => event.currentRiskLevel === 'CRITICAL').length, potentialCriticalEvents: events.filter((event) => event.potentialRiskLevel === 'CRITICAL').length, pendingReviewEvents: events.filter((event) => event.status === 'REVIEW').length, processingWorkOrders: visibleWorkOrders.filter((item) => item.statusCode === 'IN_PROGRESS').length, completedWorkOrders: visibleWorkOrders.filter((item) => item.statusCode === 'COMPLETED').length, overdueWorkOrders: 1 }, workflowAttention: { pendingReview: events.filter((event) => event.status === 'REVIEW').length, pendingRoutingConfirmation: events.filter((event) => event.status === 'REVIEW' && !event.primaryDepartment).length, observing: events.filter((event) => event.status === 'OBSERVING').length, reopened: events.filter((event) => event.status === 'REOPENED').length }, workOrderSupervision: { dueSoon: 1, overdue: 1, escalated: 1, criticalUnassigned: visibleWorkOrders.filter((item) => item.statusCode === 'ASSIGNED').length, rejected: visibleWorkOrders.filter((item) => item.statusCode === 'REJECTED').length, rerouted: visibleWorkOrders.filter((item) => item.statusCode === 'REROUTED').length }, riskTrend24h, departmentPerformance: persona.currentUser.dataScope.scopeCode === 'GLOBAL' ? [{ departmentCode: 'OU-CONSUMER-PROTECTION', departmentName: '消费者权益保护部', criticalEventCount: 1, pendingWorkOrderCount: 1, dueSoonCount: 1, overdueCount: 1, completedCount: 1 }, { departmentCode: 'OU-OPERATIONS', departmentName: '运营管理部', criticalEventCount: 0, pendingWorkOrderCount: 1, dueSoonCount: 0, overdueCount: 0, completedCount: 0 }] : [{ departmentCode: persona.currentUser.dataScope.departmentCodes[0] ?? 'UNKNOWN', departmentName: persona.currentUser.department?.name ?? '当前部门', criticalEventCount: events.filter((event) => event.currentRiskLevel === 'CRITICAL').length, pendingWorkOrderCount: visibleWorkOrders.filter((item) => item.statusCode !== 'COMPLETED').length, dueSoonCount: 1, overdueCount: 1, completedCount: visibleWorkOrders.filter((item) => item.statusCode === 'COMPLETED').length }], priorityEvents: events.slice(0, 5).map((event) => ({ eventPublicId: event.eventId, title: event.title, currentRiskLevel: event.currentRiskLevel, potentialRiskLevel: event.potentialRiskLevel, workflowStatus: event.status, responsibleDepartment: event.primaryDepartment?.name ?? null, hasWorkOrder: visibleWorkOrders.some((item) => item.eventId === event.eventId), slaStatus: 'ON_TIME', nextAction: '查看事件详情', updatedAt: event.updatedAt })), supervisionWorkOrders: visibleWorkOrders.slice(0, 5).map((item) => ({ workOrderPublicId: item.workOrderId, title: item.title, eventPublicId: item.eventId, eventTitle: eventDetails.find((event) => event.eventId === item.eventId)?.title ?? '', riskLevel: 'HIGH', statusCode: item.statusCode, slaStatusCode: 'ON_TIME', dueAt: item.dueAt, overdueDuration: 0, department: item.assigneeDepartment.name, assignee: null, latestProgress: '待处理', allowedActions: {} })), chartData: { currentRisk: distribution(events.map((event) => event.currentRiskLevel)), potentialRisk: distribution(events.map((event) => event.potentialRiskLevel)), businessCategory: distribution(events.map((event) => event.businessCategoryCode)), department: distribution(events.map((event) => event.primaryDepartment?.code ?? '待路由')), platform: distribution(events.flatMap((event) => event.platforms)), workflowStatus: distribution(events.map((event) => event.status)) } };
}
const mockReadNotifications = new Map<string, Set<string>>();
function mockNotifications(persona: MockPersona) {
  const roles = persona.currentUser.roles.map(role => role.roleCode);
  if (roles.includes('SYSTEM_ADMIN') || roles.includes('TECHNICAL_READONLY')) return [];
  const canReceiveDepartment = roles.some(role => ['BUSINESS_HANDLER', 'CONSUMER_PROTECTION', 'BRAND_PR', 'LEGAL_COMPLIANCE'].includes(role));
  if (!canReceiveDepartment) return [];
  const read = mockReadNotifications.get(persona.currentUser.userId) ?? new Set<string>();
  return workOrders.filter(order => canViewWorkOrder(persona, order)).map((order, index) => ({
    notification_code: `NT-MOCK-${index + 1}`, notification_type: 'WORK_ORDER_ASSIGNED' as const, severity: 'INFO', title: '新工单已派发',
    content: `工单 ${order.workOrderId} 已派发至${order.assigneeDepartment.name}，请及时查看。`, business_type: 'WORK_ORDER', business_code: order.workOrderId,
    target_route: `/work-orders/${order.workOrderId}`, source_action: 'WORK_ORDER_ASSIGNED', read_status: read.has(`NT-MOCK-${index + 1}`) ? 'READ' as const : 'UNREAD' as const,
    read_at: read.has(`NT-MOCK-${index + 1}`) ? now : null, created_at: order.createdAt,
  })).sort((left, right) => right.created_at.localeCompare(left.created_at));
}
function permittedEventActions(persona: MockPersona, event: EventQueryDetail): AllowedAction[] {
  const roles=persona.currentUser.roles.map(role=>role.roleCode); const early=['NEW','ANALYZED','REVIEW'].includes(event.status); const high=['HIGH','CRITICAL'].includes(event.currentRiskLevel);
  const permitted=(roles.includes('RISK_REVIEWER')||roles.includes('OPINION_ANALYST')&&!high)&&early&&!workOrders.some(order=>order.eventId===event.eventId);
  return permitted ? [{ code:'SPLIT_EVENT', enabled:true, requiredInput:['contentCodes','reason','expectedVersion','idempotencyKey'] },{ code:'MERGE_EVENT', enabled:true, requiredInput:['targetEventCode','sourceEventCodes','reason','expectedVersions','idempotencyKey'] }] : [];
}
function scopedEvent(persona: MockPersona, event: EventQueryDetail): EventQueryDetail { const copy=deepCopy(event); copy.allowedActions=permittedEventActions(persona,event); return copy; }
function hasAction(actions: AllowedAction[], code: AllowedAction['code']) { return actions.some((item) => item.code === code && item.enabled); }
function compareDirection(direction: string | null) { return direction === 'ASC' ? 1 : -1; }
function eventList(request: Request, persona: MockPersona) {
  const query = new URL(request.url).searchParams;
  const sentimentScope = query.get('sentimentScope') ?? 'NEGATIVE';
  const filtered = eventDetails.filter((event) => canViewEvent(persona, event)).filter((event) =>
    (!query.get('keyword') || `${event.title} ${event.summary}`.includes(query.get('keyword')!)) &&
    (!query.get('status') || event.status === query.get('status')) &&
    (!query.get('currentRiskLevel') || event.currentRiskLevel === query.get('currentRiskLevel')) &&
    (!query.get('potentialRiskLevel') || event.potentialRiskLevel === query.get('potentialRiskLevel')) &&
    (!query.get('businessCategoryCode') || event.businessCategoryCode === query.get('businessCategoryCode')) &&
    (!query.get('platformCode') || event.platforms.includes(query.get('platformCode') as typeof event.platforms[number])) &&
    (!query.get('publishedFrom') || event.lastPublishedAt >= query.get('publishedFrom')!) &&
    (!query.get('publishedTo') || event.firstPublishedAt <= query.get('publishedTo')!) &&
    (sentimentScope === 'ALL' || event.eventSentiment === sentimentScope),
  );
  const sortBy = query.get('sortBy') ?? 'lastPublishedAt'; const direction = compareDirection(query.get('sortDirection'));
  const risk = (value: string) => ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'].indexOf(value);
  filtered.sort((left, right) => {
    const values: Record<string, number | string> = {
      lastPublishedAt: left.lastPublishedAt, firstPublishedAt: left.firstPublishedAt, updatedAt: left.updatedAt,
      currentRiskLevel: risk(left.currentRiskLevel), potentialRiskLevel: risk(left.potentialRiskLevel), contentCount: left.contentCount,
    };
    const other: Record<string, number | string> = {
      lastPublishedAt: right.lastPublishedAt, firstPublishedAt: right.firstPublishedAt, updatedAt: right.updatedAt,
      currentRiskLevel: risk(right.currentRiskLevel), potentialRiskLevel: risk(right.potentialRiskLevel), contentCount: right.contentCount,
    };
    const value = values[sortBy] < other[sortBy] ? -1 : values[sortBy] > other[sortBy] ? 1 : left.eventId.localeCompare(right.eventId);
    return value * direction;
  });
  const pageNo = Math.max(1, Number(query.get('pageNo') ?? 1)); const pageSize = Math.min(100, Math.max(1, Number(query.get('pageSize') ?? 20)));
  const start = (pageNo - 1) * pageSize;
  return { items: filtered.slice(start, start + pageSize).map(({ fullSummary, representativeContent, memberContentStats, machineAnalysisSummary, aggregationRuleVersion, humanReview, createdAt, ...summary }) => summary), page: { pageNo, pageSize, totalCount: filtered.length, totalPages: Math.ceil(filtered.length / pageSize) } };
}
function eventContentList(eventId: string, request: Request) {
  const query = new URL(request.url).searchParams; const sortBy = query.get('sortBy') ?? 'publishedAt'; const direction = compareDirection(query.get('sortDirection'));
  const risk = (value: string | null) => value === null ? -1 : ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'].indexOf(value);
  const rows = deepCopy(eventContents[eventId] ?? []).sort((left, right) => {
    const leftValue = sortBy === 'currentRiskLevel' ? risk(left.currentRiskLevel) : sortBy === 'potentialRiskLevel' ? risk(left.potentialRiskLevel) : left.publishedAt;
    const rightValue = sortBy === 'currentRiskLevel' ? risk(right.currentRiskLevel) : sortBy === 'potentialRiskLevel' ? risk(right.potentialRiskLevel) : right.publishedAt;
    const value = leftValue < rightValue ? -1 : leftValue > rightValue ? 1 : left.contentId.localeCompare(right.contentId);
    return value * direction;
  });
  const pageNo = Math.max(1, Number(query.get('pageNo') ?? 1)); const pageSize = Math.min(100, Math.max(1, Number(query.get('pageSize') ?? 20))); const start = (pageNo - 1) * pageSize;
  return { items: rows.slice(start, start + pageSize), page: { pageNo, pageSize, totalCount: rows.length, totalPages: Math.ceil(rows.length / pageSize) } };
}
function opinionDetail(contentId: string, persona: MockPersona): OpinionDetail | Response {
  for (const event of eventDetails) {
    const content = eventContents[event.eventId]?.find((item) => item.contentId === contentId);
    if (!content) continue;
    if (!canViewEvent(persona, event)) return forbidden();
    return {
      contentId: content.contentId,
      title: content.title,
      summary: content.textSummary,
      platformCode: content.platformCode,
      platformName: content.platformCode,
      platformNatureCode: content.platformNatureCode,
      publisherName: content.publisher.name,
      publisherType: content.publisher.type,
      publisherVerified: content.publisher.verified,
      followerCount: content.publisher.followerCount,
      publishedAt: content.publishedAt,
      likeCount: content.likeCount,
      favoriteCount: content.favoriteCount,
      commentCount: content.commentCount,
      shareCount: content.repostCount,
      isRelevant: content.latestAnalysis?.relevanceCode === 'RELEVANT' ? true : null,
      businessCategoryCode: content.businessCategoryCode,
      businessCategoryName: event.businessCategoryName,
      currentRiskLevel: content.currentRiskLevel,
      potentialRiskLevel: content.potentialRiskLevel,
      analysisStatus: content.latestAnalysis?.analysisStatus ?? null,
      eventId: event.eventId,
      eventStatus: event.status,
      primaryDepartmentCode: event.primaryDepartment?.code ?? null,
      primaryDepartmentName: event.primaryDepartment?.name ?? null,
      contentText: content.textSummary,
      sourceUrl: null,
      publisher: {
        publisherId: `PUB-${content.platformCode}-MOCK`,
        sourceAccountId: null,
        displayName: content.publisher.name,
        publisherType: content.publisher.type,
        verified: content.publisher.verified,
        followerCount: content.publisher.followerCount,
        profileUrl: null,
      },
      platform: { platformCode: content.platformCode, platformName: content.platformCode, platformNatureCode: content.platformNatureCode },
      comments: [],
      latestMetric: {
        snapshotAt: now,
        likeCount: content.likeCount,
        favoriteCount: content.favoriteCount,
        commentCount: content.commentCount,
        repostCount: content.repostCount,
        shareCount: content.repostCount,
        viewCount: null,
      },
      machineAnalysis: content.latestAnalysis ? {
        analysisId: `ANA-${content.contentId}`,
        analysisKey: content.latestAnalysis.analysisKey,
        analysisVersion: 1,
        analysisStatus: content.latestAnalysis.analysisStatus,
        relevanceCode: content.latestAnalysis.relevanceCode,
        sentimentCode: content.latestAnalysis.sentimentCode,
        businessCategoryCode: content.latestAnalysis.businessCategoryCode,
        issueCode: content.latestAnalysis.issueCode,
        currentRiskLevel: content.latestAnalysis.currentRiskLevel,
        potentialRiskLevel: content.latestAnalysis.potentialRiskLevel,
        confidence: content.latestAnalysis.confidence,
        manualReviewSuggested: true,
        analysisSourceCode: 'MODEL_ASSISTED',
        modelName: 'mock-provider',
        modelVersion: 'mock',
        promptVersion: 'content-analysis-agent-v1',
        analyzedAt: now,
      } : null,
      humanReview: null,
      event: { eventId: event.eventId, eventCode: event.eventCode, title: event.title, status: event.status, currentRiskLevel: event.currentRiskLevel, potentialRiskLevel: event.potentialRiskLevel },
    };
  }
  return notFound();
}

function assistantResponse(event: EventQueryDetail, question: string): AssistantChatResponse {
  const hasRisk = /风险|趋势|烈度|等级/.test(question);
  const hasStatus = /状态|现状|进展|目前|当前/.test(question);
  const hasReview = /复核|人工审核/.test(question);
  const hasRouting = /路由|部门|负责/.test(question);
  const hasWorkOrders = /工单|处置/.test(question);
  const hasTimeline = /时间线|发展|经过|传播/.test(question);
  const hasNext = /下一步|接下来|应该做什么|需要处理/.test(question);
  const hasManualReviewReason = hasReview && /为什么|为何|原因/.test(question);

  const tools: AssistantChatResponse['usedTools'] = ['get_event_context'];
  const references: AssistantChatResponse['references'] = [{ referenceType: 'EVENT', resourcePublicId: event.eventId, title: event.title, summary: event.summary }];

  let answer: string;
  if (hasManualReviewReason) {
    tools.push('get_latest_risk', 'get_latest_review', 'get_latest_routing');
    const department = event.primaryDepartment?.name ?? event.primaryDepartment?.code;
    answer = `【核心结论】\n事件“${event.title}”需要人工复核：系统研判已识别风险信号，但不能替代对业务事实、影响范围和处置口径的最终确认。\n\n【风险依据】\n当前风险为 ${event.currentRiskLevel}，潜在风险为 ${event.potentialRiskLevel}；事件涉及费用说明、账单展示与用户理解差异，且存在进一步扩散的可能。\n\n【责任归属】\n${department ? `当前主责部门为 ${department}，仍需结合复核结论确认处置分工。` : '当前尚未确认主责部门；请在复核结论明确后同步确认责任路由。'}\n\n【建议动作】\n由风险复核人员确认当前与潜在风险、核验费用说明及客服口径是否一致，并在结论明确后确认主责部门和后续处置。以上为辅助研判建议，不自动修改风险、路由或工单状态。`;
  } else if (hasRisk) {
    tools.push('get_latest_risk');
    answer = `事件“${event.title}”当前风险为 ${event.currentRiskLevel}，潜在风险为 ${event.potentialRiskLevel}。\n风险依据来自 ${event.riskAssessmentSource === 'FORMAL_M4' ? '事件级风险评估（M4 正式）' : '聚合风险摘要'}。\n建议人工核对正式评估明细，风险等级不自动用于下一步路由或处置。`;
  } else if (hasReview) {
    tools.push('get_latest_review');
    answer = `事件“${event.title}”尚未进行人工复核。\n人工复核状态和确认结果需在事件详情页查看完整记录。复核不替代正式业务操作。`;
  } else if (hasRouting) {
    tools.push('get_latest_routing');
    answer = `事件“${event.title}”${event.primaryDepartment ? `主责部门为 ${event.primaryDepartment.name ?? event.primaryDepartment.code}` : '尚未确认主责部门'}。\n部门路由信息为只读数据，不自动执行任何路由操作，需人工确认后生效。`;
  } else if (hasWorkOrders || hasNext) {
    tools.push('get_event_work_orders');
    answer = `事件“${event.title}”当前状态为 ${event.status}。\n${event.status === 'NEW' ? '事件刚创建，需先由人工确认风险等级。' : event.status === 'REVIEW' ? '事件待人工复核，建议尽快完成风险确认。' : event.status === 'ROUTED' ? '事件已路由至部门，跟进部门接单情况。' : event.status === 'PROCESSING' ? '事件处理中，持续跟踪处置进展。' : event.status === 'OBSERVING' ? '事件处于观察期，关注后续舆情变化。' : event.status === 'CLOSED' ? '事件已关闭，可按归档流程处理。' : '请查看事件详情页获取完整处置进展。'}`;
    if (hasNext) answer += `\n下一步建议：${event.status === 'NEW' ? '先由人工完成风险复核' : event.status === 'REVIEW' ? '确认人工复核结果后进入部门路由' : event.status === 'ROUTED' ? '跟进部门处理进展' : '持续跟踪现有工单与事件变化'}；该建议不执行任何操作。`;
  } else if (hasTimeline) {
    answer = `事件“${event.title}”共有 ${event.contentCount} 条成员内容，覆盖 ${event.platforms.join('、')}。\n时间线和传播趋势需在事件详情页查看完整趋势图表。`;
  } else if (hasStatus) {
    answer = `事件“${event.title}”当前状态为 ${event.status}。事件共有 ${event.contentCount} 条成员内容，覆盖 ${event.platforms.join('、')}。\n如果 ${event.status === 'NEW' ? '需要先进行风险评估' : '需要了解风险或处置进展'}，可以继续提问。`;
  } else {
    answer = `事件“${event.title}”当前状态为 ${event.status}，当前风险为 ${event.currentRiskLevel}。\n您可以继续询问风险等级、人工复核、部门路由、关联工单等具体方面。以上为只读上下文汇总，未执行或确认任何业务操作。`;
  }

  const isDemoManualReview = event.eventId === 'EVT-000SMX3R5ZM01' && hasManualReviewReason;
  return {
    answer,
    answerMode: isDemoManualReview ? 'MODEL' : 'TEMPLATE_FALLBACK',
    references,
    warnings: isDemoManualReview ? [] : [
      { code: 'TEMPLATE_FALLBACK', level: 'INFO', message: '当前为稳定模板回答，不代表大模型判断或正式业务结论。' },
      { code: 'MODEL_NOT_ENABLED', level: 'INFO', message: '助手模型调用未启用，已使用模板回答。' },
    ],
    usedTools: tools,
    toolResults: tools.map((tool) => ({ tool, success: true, durationMs: 1, resourcePublicId: event.eventId, errorType: null, data: tool === 'get_event_context' ? { title: event.title, status: event.status } : { exists: true } })),
    quickQuestions: ['这个事件目前是什么状态？', '为什么是这个风险等级？', '是否已经完成人工复核？', '哪个部门负责？', '工单处理到哪一步？', '下一步应该做什么？'],
    suggestedActions: [
      { actionCode: 'OPEN_EVENT_DETAIL', label: '查看事件详情', description: '回到当前事件的完整上下文。', targetPageType: 'EVENT_DETAIL', resourcePublicId: event.eventId, requiresHumanConfirmation: true },
      { actionCode: 'REFRESH_ASSISTANT_CONTEXT', label: '刷新助手上下文', description: '重新读取当前事件的只读数据。', targetPageType: 'EVENT_DETAIL', resourcePublicId: event.eventId, requiresHumanConfirmation: true },
    ],
  };
}

function genericAssistantResponse(pageType: string, question: string): AssistantChatResponse {
  const pageName: Record<string, string> = {
    DASHBOARD: '态势总览', EVENT_LIST: '舆情事件列表', WORK_ORDER_LIST: '工单处理队列',
    WORK_ORDER_DETAIL: '工单详情', KNOWLEDGE_SEARCH: '知识检索', CASE_DETAIL: '案例详情',
    SOP_DETAIL: 'SOP 详情', OTHER: '当前页面',
  };
  const hasRisk = /风险|趋势|烈度|等级/.test(question);
  const hasStatus = /状态|进展|目前|当前|超时/.test(question);
  let answer: string;
  if (hasRisk) {
    answer = `${pageName[pageType] ?? '当前页面'}：如需查看具体风险分析和趋势预测，请导航至事件详情页使用招小喵助手。汇总数据可在态势总览中查看。`;
  } else if (hasStatus) {
    answer = `${pageName[pageType] ?? '当前页面'}：如需了解具体事件或工单的处理状态，请打开对应详情页。当前页面的数据仅供宏观参考。`;
  } else {
    answer = `${pageName[pageType] ?? '当前页面'}：您可以直接导航至事件详情页、工单详情页使用招小喵的完整能力。如需了解当前页面的汇总信息，请继续提问。`;
  }
  return {
    answer,
    answerMode: 'TEMPLATE_FALLBACK',
    references: [],
    warnings: [
      { code: 'TEMPLATE_FALLBACK', level: 'INFO', message: '当前为稳定模板回答，不代表大模型判断或正式业务结论。' },
      { code: 'MODEL_NOT_ENABLED', level: 'INFO', message: '助手模型调用未启用，已使用模板回答。' },
    ],
    usedTools: [],
    toolResults: [],
    quickQuestions: [],
    suggestedActions: [],
  };
}

export const handlers = [
  http.get('*/api/v1/me', () => HttpResponse.json(envelope(deepCopy(getActiveMockPersona().currentUser)))),
  http.get('*/api/v1/notifications/unread-count', () => HttpResponse.json(envelope({ unreadCount: mockNotifications(getActiveMockPersona()).filter(item => item.read_status === 'UNREAD').length }))),
  http.get('*/api/v1/notifications/recent', ({ request }) => { const limit = Math.min(8, Math.max(1, Number(new URL(request.url).searchParams.get('limit') ?? 8))); return HttpResponse.json(envelope(mockNotifications(getActiveMockPersona()).slice(0, limit))); }),
  http.get('*/api/v1/notifications', ({ request }) => { const query = new URL(request.url).searchParams; const filter = query.get('filter') ?? 'ALL'; const items = mockNotifications(getActiveMockPersona()).filter(item => filter === 'ALL' || item.read_status === filter); const pageSize = Math.min(100, Math.max(1, Number(query.get('pageSize') ?? 20))); const pageNo = Math.max(1, Number(query.get('pageNo') ?? 1)); const start = (pageNo - 1) * pageSize; return HttpResponse.json(envelope({ items: items.slice(start, start + pageSize), page: { pageNo, pageSize, totalCount: items.length, totalPages: Math.ceil(items.length / pageSize) } })); }),
  http.patch('*/api/v1/notifications/:notificationCode/read', ({ params }) => { const userId = getActiveMockPersona().currentUser.userId; const read = mockReadNotifications.get(userId) ?? new Set<string>(); read.add(String(params.notificationCode)); mockReadNotifications.set(userId, read); return HttpResponse.json(envelope({ notificationCode: String(params.notificationCode), read: true })); }),
  http.post('*/api/v1/notifications/read-all', () => { const userId = getActiveMockPersona().currentUser.userId; const read = mockReadNotifications.get(userId) ?? new Set<string>(); mockNotifications(getActiveMockPersona()).forEach(item => read.add(item.notification_code)); mockReadNotifications.set(userId, read); return HttpResponse.json(envelope({ readAll: true })); }),
  http.get('*/api/v1/dashboard/demo-overview', () => HttpResponse.json(envelope(mockDashboard(getActiveMockPersona())))),
  http.get('*/api/v1/dashboard/management-overview', () => HttpResponse.json(envelope(mockManagementDashboard(getActiveMockPersona())))),
  http.get('*/api/v1/events/workflow-summaries', () => HttpResponse.json(envelope(mockWorkflowSummaries(getActiveMockPersona())))),
  http.get('*/api/v1/events', ({ request }) => HttpResponse.json(envelope(eventList(request, getActiveMockPersona())))),
  http.get('*/api/v1/events/:eventId/metrics/timeline', ({ params }) => {
    const event = eventDetails.find((item) => item.eventId === params.eventId); if (!event) return notFound();
    return canViewEvent(getActiveMockPersona(), event) ? HttpResponse.json(envelope(deterministicTrend(event.eventId).timeline)) : forbidden();
  }),
  http.get('*/api/v1/events/:eventId/prediction/latest', ({ params }) => {
    const event = eventDetails.find((item) => item.eventId === params.eventId); if (!event) return notFound();
    return canViewEvent(getActiveMockPersona(), event) ? HttpResponse.json(envelope(deterministicTrend(event.eventId).prediction)) : forbidden();
  }),
  http.post('*/api/v1/events/:eventId/prediction/recalculate', ({ params }) => {
    const event = eventDetails.find((item) => item.eventId === params.eventId); if (!event) return notFound();
    const roles = getActiveMockPersona().currentUser.roles.map((role) => role.roleCode);
    if (!canViewEvent(getActiveMockPersona(), event) || !roles.some((role) => role === 'OPINION_ANALYST' || role === 'RISK_REVIEWER')) return forbidden();
    return HttpResponse.json(envelope(deterministicTrend(event.eventId).prediction));
  }),
  http.get('*/api/v1/events/:eventId', ({ params }) => {
    const event = eventDetails.find((item) => item.eventId === params.eventId);
    if (!event) return notFound();
    return canViewEvent(getActiveMockPersona(), event) ? HttpResponse.json(envelope(scopedEvent(getActiveMockPersona(), event))) : forbidden();
  }),
  http.get('*/api/v1/events/:eventId/contents', ({ params, request }) => {
    const event = eventDetails.find((item) => item.eventId === params.eventId);
    if (!event) return notFound();
    return canViewEvent(getActiveMockPersona(), event) ? HttpResponse.json(envelope(eventContentList(event.eventId, request))) : forbidden();
  }),
  http.post('*/api/v1/events/:eventId/split/preview', async ({ params, request }) => {
    const event=eventDetails.find(item=>item.eventId===params.eventId); const body=await request.json() as { contentCodes?:string[]; expectedVersion?:number }; if(!event)return notFound(); if(!canViewEvent(getActiveMockPersona(),event)||!hasAction(permittedEventActions(getActiveMockPersona(),event),'SPLIT_EVENT'))return forbidden(); if(body.expectedVersion!==event.version)return versionConflict(); const selected=body.contentCodes??[]; const members=eventContents[event.eventId]??[]; const allowed=selected.length>0&&selected.length<members.length&&selected.every(code=>members.some(member=>member.contentId===code)); return HttpResponse.json(envelope({allowed,prohibitedReasons:allowed?[]:['必须选择部分且属于该事件的核心舆情。'],contentCounts:{[event.eventCode]:members.length},expectedContentCount:selected.length,duplicateContentCount:0,businessCategoryConflicts:[],issueCodeConflicts:[],riskConflicts:[],estimatedBusinessCategoryCode:event.businessCategoryCode,estimatedIssueCode:event.issueCode,estimatedCurrentRiskLevel:event.currentRiskLevel,estimatedPotentialRiskLevel:event.potentialRiskLevel,impactHints:['Mock 演示：真实模式由后端事务执行。']}));
  }),
  http.post('*/api/v1/events/:eventId/split', async ({ params, request }) => {
    const event=eventDetails.find(item=>item.eventId===params.eventId); const body=await request.json() as { contentCodes?:string[]; newEventTitle?:string; expectedVersion?:number }; if(!event)return notFound(); if(!canViewEvent(getActiveMockPersona(),event)||!hasAction(permittedEventActions(getActiveMockPersona(),event),'SPLIT_EVENT'))return forbidden(); if(body.expectedVersion!==event.version)return versionConflict(); const selected=new Set(body.contentCodes??[]); const members=eventContents[event.eventId]??[]; if(!selected.size||members.length-selected.size<1||[...selected].some(code=>!members.some(member=>member.contentId===code)))return error('VALIDATION_ERROR','拆分内容选择不合法。',400); const newCode=`EVT-MOCK-SPLIT-${eventDetails.length+1}`; const moved=members.filter(member=>selected.has(member.contentId)); eventContents[event.eventId]=members.filter(member=>!selected.has(member.contentId)); const created:EventQueryDetail={...deepCopy(event),eventId:newCode,eventCode:newCode,title:body.newEventTitle?.trim()||moved[0].title||'人工拆分事件',summary:moved[0].textSummary,fullSummary:moved[0].textSummary,status:'REVIEW',contentCount:moved.length,platforms:[...new Set(moved.map(member=>member.platformCode))],representativeContentId:moved[0].contentId,representativeContent:{contentId:moved[0].contentId,title:moved[0].title,textSummary:moved[0].textSummary,platformCode:moved[0].platformCode,publishedAt:moved[0].publishedAt},memberContentStats:{totalCount:moved.length,primaryContentCount:moved.length,platformCount:new Set(moved.map(member=>member.platformCode)).size,allRelatedContentCount:moved.length,allRelatedPlatformCount:new Set(moved.map(member=>member.platformCode)).size,allRelatedPublisherCount:moved.length},version:0,createdAt:now,updatedAt:now,adjustmentRecords:[]}; eventContents[newCode]=moved; event.contentCount=eventContents[event.eventId].length; event.memberContentStats.totalCount=event.contentCount; event.memberContentStats.primaryContentCount=event.contentCount; event.version+=1; eventDetails.push(created); return HttpResponse.json(envelope({adjustmentRecordCode:`EAR-MOCK-${Date.now()}`,operationType:'SPLIT',targetEventCode:event.eventCode,newEventCodes:[newCode],sourceEventCodes:[event.eventCode],idempotentReplay:false}));
  }),
  http.post('*/api/v1/events/merge/preview', async ({ request }) => {
    const body=await request.json() as { targetEventCode?:string; sourceEventCodes?:string[]; expectedVersions?:Record<string,number> }; const events=[body.targetEventCode,...(body.sourceEventCodes??[])].map(code=>eventDetails.find(item=>item.eventCode===code)).filter((item):item is EventQueryDetail=>Boolean(item)); if(events.length!==(body.sourceEventCodes??[]).length+1)return notFound(); if(events.some(event=>!canViewEvent(getActiveMockPersona(),event)||!hasAction(permittedEventActions(getActiveMockPersona(),event),'MERGE_EVENT')))return forbidden(); if(events.some(event=>body.expectedVersions?.[event.eventCode]!==event.version))return versionConflict(); const count=events.flatMap(event=>eventContents[event.eventId]??[]).length; return HttpResponse.json(envelope({allowed:true,prohibitedReasons:[],contentCounts:Object.fromEntries(events.map(event=>[event.eventCode,(eventContents[event.eventId]??[]).length])),expectedContentCount:count,duplicateContentCount:0,businessCategoryConflicts:[],issueCodeConflicts:[],riskConflicts:[],estimatedBusinessCategoryCode:events[0].businessCategoryCode,estimatedIssueCode:events[0].issueCode,estimatedCurrentRiskLevel:events[0].currentRiskLevel,estimatedPotentialRiskLevel:events[0].potentialRiskLevel,impactHints:['Mock 演示：真实模式由后端事务执行。']}));
  }),
  http.post('*/api/v1/events/merge', async ({ request }) => {
    const body=await request.json() as { targetEventCode?:string; sourceEventCodes?:string[]; expectedVersions?:Record<string,number> }; const target=eventDetails.find(item=>item.eventCode===body.targetEventCode); const sources=(body.sourceEventCodes??[]).map(code=>eventDetails.find(item=>item.eventCode===code)); if(!target||sources.some(item=>!item))return notFound(); const items=[target,...sources as EventQueryDetail[]]; if(items.some(event=>!canViewEvent(getActiveMockPersona(),event)||!hasAction(permittedEventActions(getActiveMockPersona(),event),'MERGE_EVENT')))return forbidden(); if(items.some(event=>body.expectedVersions?.[event.eventCode]!==event.version))return versionConflict(); for(const source of sources as EventQueryDetail[]){eventContents[target.eventId]=[...(eventContents[target.eventId]??[]),...(eventContents[source.eventId]??[])]; eventContents[source.eventId]=[]; source.isActive=false; source.mergedIntoEventCode=target.eventCode; source.version+=1;} target.contentCount=eventContents[target.eventId].length; target.memberContentStats.totalCount=target.contentCount; target.memberContentStats.primaryContentCount=target.contentCount; target.status='REVIEW'; target.version+=1; return HttpResponse.json(envelope({adjustmentRecordCode:`EAR-MOCK-${Date.now()}`,operationType:'MERGE',targetEventCode:target.eventCode,newEventCodes:[],sourceEventCodes:body.sourceEventCodes??[],idempotentReplay:false}));
  }),
  http.get('*/api/v1/opinions/:opinionId', ({ params }) => {
    const result = opinionDetail(String(params.opinionId), getActiveMockPersona());
    return result instanceof Response ? result : HttpResponse.json(envelope(result));
  }),
  http.post('*/api/v1/assistant/chat', async ({ request }) => {
    const VALID_PAGE_TYPES = ['DASHBOARD', 'EVENT_LIST', 'EVENT_DETAIL', 'WORK_ORDER_LIST', 'WORK_ORDER_DETAIL', 'KNOWLEDGE_SEARCH', 'CASE_DETAIL', 'SOP_DETAIL', 'OTHER'];
    const body = await request.json() as { pageType?: string; resourcePublicId?: string; question?: string };
    if (!body.pageType || !VALID_PAGE_TYPES.includes(body.pageType) || !body.question?.trim()) {
      return error('VALIDATION_ERROR', '助手请求参数不合法。', 400);
    }
    if (body.pageType === 'EVENT_DETAIL' && body.resourcePublicId?.trim()) {
      const event = eventDetails.find((item) => item.eventId === body.resourcePublicId);
      if (!event) return notFound();
      if (!canViewEvent(getActiveMockPersona(), event)) return forbidden();
      return HttpResponse.json(envelope(assistantResponse(event, body.question)));
    }
    // Generic template response for non-event pages or missing resourcePublicId
    return HttpResponse.json(envelope(genericAssistantResponse(body.pageType, body.question)));
  }),
  http.get('*/api/v1/work-orders', ({ request }) => {
    const persona = getActiveMockPersona(); const query = new URL(request.url).searchParams;
    const items = workOrders.filter((order) => canViewWorkOrder(persona, order)).filter((order) =>
      (!query.get('statusCode') || order.statusCode === query.get('statusCode')) && (!query.get('assigneeDepartmentCode') || order.assigneeDepartment.code === query.get('assigneeDepartmentCode')),
    ).map((order) => scopedWorkOrder(persona, order));
    return HttpResponse.json(envelope({ items, page: { pageNo: 1, pageSize: 50, totalCount: items.length, totalPages: 1 } }));
  }),
  http.get('*/api/v1/work-orders/:workOrderId', ({ params }) => { const order = workOrders.find((item) => item.workOrderId === params.workOrderId); return !order ? notFound() : canViewWorkOrder(getActiveMockPersona(), order) ? HttpResponse.json(envelope(scopedWorkOrder(getActiveMockPersona(), order))) : forbidden(); }),
  http.post('*/api/v1/work-orders/:workOrderId/acceptance', async ({ params, request }) => { const order = workOrders.find((item) => item.workOrderId === params.workOrderId); const persona = getActiveMockPersona(); if (!order) return notFound(); if (!hasAction(permittedWorkOrderActions(persona, order), 'ACCEPT_WORK_ORDER')) return forbidden(); const body = await request.json() as { expectedVersion: number }; if (body.expectedVersion !== order.version) return versionConflict(); if (order.statusCode !== 'ASSIGNED') return stateDenied(); order.statusCode = 'ACCEPTED'; order.version += 1; setWorkOrderActions(order); return HttpResponse.json(envelope(scopedWorkOrder(persona, order))); }),
  http.post('*/api/v1/work-orders/:workOrderId/start', async ({ params, request }) => { const order = workOrders.find((item) => item.workOrderId === params.workOrderId); const persona = getActiveMockPersona(); if (!order) return notFound(); if (!hasAction(permittedWorkOrderActions(persona, order), 'START_WORK_ORDER')) return forbidden(); const body = await request.json() as { expectedVersion: number }; if (body.expectedVersion !== order.version) return versionConflict(); if (order.statusCode !== 'ACCEPTED') return stateDenied(); order.statusCode = 'IN_PROGRESS'; order.version += 1; setWorkOrderActions(order); return HttpResponse.json(envelope(scopedWorkOrder(persona, order))); }),
  http.post('*/api/v1/work-orders/:workOrderId/feedback', async ({ params, request }) => { const order = workOrders.find((item) => item.workOrderId === params.workOrderId); const persona = getActiveMockPersona(); if (!order) return notFound(); if (!hasAction(permittedWorkOrderActions(persona, order), 'SUBMIT_WORK_ORDER_FEEDBACK')) return forbidden(); const body = await request.json() as WorkOrderFeedbackRequest; if (body.expectedVersion !== order.version) return versionConflict(); if (order.statusCode !== 'IN_PROGRESS') return stateDenied(); order.statusCode = 'COMPLETED'; order.version += 1; setWorkOrderActions(order); return HttpResponse.json(envelope(scopedWorkOrder(persona, order))); }),
  http.post('*/api/v1/work-orders/:workOrderId/rejections', async ({ params, request }) => { const order = workOrders.find((item) => item.workOrderId === params.workOrderId); const persona = getActiveMockPersona(); if (!order) return notFound(); if (!hasAction(permittedWorkOrderActions(persona, order), 'REJECT_WORK_ORDER')) return forbidden(); const body = await request.json() as WorkOrderRejectionRequest; if (body.expectedVersion !== order.version) return versionConflict(); if (order.statusCode !== 'ASSIGNED') return stateDenied(); order.statusCode = 'REJECTED'; order.version += 1; order.rejection = { reasonCode: body.reasonCode, reason: body.reason, rejectedAt: now }; setWorkOrderActions(order); return HttpResponse.json(envelope(scopedWorkOrder(persona, order))); }),
];
