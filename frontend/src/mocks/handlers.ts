import { http, HttpResponse } from 'msw';
import type { AllowedAction, EventQueryDetail, WorkOrder, WorkOrderFeedbackRequest, WorkOrderRejectionRequest } from '../api/contract';
import type { OpinionDetail } from '../api/opinions';
import type { AssistantChatResponse } from '../api/assistant';
import { dashboardOverview, eventContents, eventDetails, setWorkOrderActions, workOrders } from './data';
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
  const asksRisk = /风险|趋势|烈度/.test(question);
  const tools: AssistantChatResponse['usedTools'] = ['get_event_context'];
  const references: AssistantChatResponse['references'] = [{ referenceType: 'EVENT', resourcePublicId: event.eventId, title: event.title, summary: event.summary }];
  let answer = `以下内容基于当前已存事件数据生成，仅供人工研判参考，不会自动修改风险、复核、路由、工单、案例或 SOP。\n\n事件：${event.title}（${event.eventId}）\n当前风险：${event.currentRiskLevel}；潜在风险：${event.potentialRiskLevel}。`;
  if (asksRisk) {
    tools.push('get_latest_risk');
    answer += `\n建议人工核对当前风险 ${event.currentRiskLevel} 与潜在风险 ${event.potentialRiskLevel} 的正式评估明细。`;
  }
  return {
    answer,
    answerMode: 'TEMPLATE_FALLBACK',
    references,
    warnings: [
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

export const handlers = [
  http.get('*/api/v1/me', () => HttpResponse.json(envelope(deepCopy(getActiveMockPersona().currentUser)))),
  http.get('*/api/v1/dashboard/overview', () => HttpResponse.json(envelope(dashboardOverview()))),
  http.get('*/api/v1/events', ({ request }) => HttpResponse.json(envelope(eventList(request, getActiveMockPersona())))),
  http.get('*/api/v1/events/:eventId', ({ params }) => {
    const event = eventDetails.find((item) => item.eventId === params.eventId);
    if (!event) return notFound();
    return canViewEvent(getActiveMockPersona(), event) ? HttpResponse.json(envelope(deepCopy(event))) : forbidden();
  }),
  http.get('*/api/v1/events/:eventId/contents', ({ params, request }) => {
    const event = eventDetails.find((item) => item.eventId === params.eventId);
    if (!event) return notFound();
    return canViewEvent(getActiveMockPersona(), event) ? HttpResponse.json(envelope(eventContentList(event.eventId, request))) : forbidden();
  }),
  http.get('*/api/v1/opinions/:opinionId', ({ params }) => {
    const result = opinionDetail(String(params.opinionId), getActiveMockPersona());
    return result instanceof Response ? result : HttpResponse.json(envelope(result));
  }),
  http.post('*/api/v1/assistant/chat', async ({ request }) => {
    const body = await request.json() as { pageType?: string; resourcePublicId?: string; question?: string };
    if (body.pageType !== 'EVENT_DETAIL' || !body.resourcePublicId?.trim() || !body.question?.trim()) {
      return error('VALIDATION_ERROR', '助手请求参数不合法。', 400);
    }
    const event = eventDetails.find((item) => item.eventId === body.resourcePublicId);
    if (!event) return notFound();
    if (!canViewEvent(getActiveMockPersona(), event)) return forbidden();
    return HttpResponse.json(envelope(assistantResponse(event, body.question)));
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
