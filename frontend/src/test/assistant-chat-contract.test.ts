import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, describe, expect, it } from 'vitest';
import { handlers } from '../mocks/handlers';
import { setActiveMockPersona } from '../mocks/identity';
import { ASSISTANT_INITIAL_QUICK_QUESTIONS, assistantContextReducer, assistantEventContext, assistantPageContextForPath, assistantQuickQuestionsForContext, assistantRequestErrorMessage, canUseAssistantContext } from '../components/AssistantLauncher';
import { ApiRequestError, resolveApiMode, shouldEnableMsw } from '../api/client';

const server = setupServer(...handlers);
beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
afterEach(() => { server.resetHandlers(); setActiveMockPersona('OPINION_MANAGER'); });
afterAll(() => server.close());

describe('招小喵助手聊天合同', () => {
  it('只接受详情响应中的 EVT 公共编号，不会将数字路由参数作为上下文', () => {
    expect(assistantEventContext('EVT-0215NY607ZWV5')).toMatchObject({ resourcePublicId: 'EVT-0215NY607ZWV5', loading: false });
    expect(assistantEventContext('7002', true)).toMatchObject({ resourcePublicId: undefined, loading: true });
  });

  it('事件详情和工单业务响应中的 EVT 编号均可启用助手', () => {
    const eventDetail = { eventId: 'EVT-0215NY607ZWV5' };
    const workOrderDetail = { workOrderId: 'WO-0215NY607ZWV5', event: { eventId: 'EVT-0215NY607ZWV5' } };
    expect(canUseAssistantContext(assistantEventContext(eventDetail.eventId))).toBe(true);
    expect(canUseAssistantContext(assistantEventContext(workOrderDetail.event.eventId))).toBe(true);
    expect(canUseAssistantContext(assistantEventContext(workOrderDetail.workOrderId))).toBe(false);
  });

  it('态势总览和事件列表未选中事件时不具备可请求上下文', () => {
    expect(canUseAssistantContext(undefined)).toBe(false);
    expect(canUseAssistantContext(assistantEventContext(undefined))).toBe(false);
    expect(canUseAssistantContext(assistantEventContext('EVT-0215NY607ZWV5', true))).toBe(false);
  });

  it('离开事件页面清除旧上下文，且旧页面卸载不会清除新页面上下文', () => {
    const initial = { owner: undefined, context: undefined };
    const event = assistantContextReducer(initial, { type: 'REGISTER', owner: 'event-page', context: assistantEventContext('EVT-0215NY607ZWV5') });
    expect(canUseAssistantContext(event.context)).toBe(true);
    expect(assistantContextReducer(event, { type: 'UNREGISTER', owner: 'event-page' }).context).toBeUndefined();

    const workOrder = assistantContextReducer(event, { type: 'REGISTER', owner: 'work-order-page', context: assistantEventContext('EVT-0215NY607ZWV6') });
    expect(assistantContextReducer(workOrder, { type: 'UNREGISTER', owner: 'event-page' })).toEqual(workOrder);
  });

  it('无事件、加载中或非法编号时不会形成 UNSUPPORTED_PAGE 请求', () => {
    const contexts = [undefined, assistantEventContext(undefined), assistantEventContext('7002'), assistantEventContext('EVT-0215NY607ZWV5', true)];
    expect(contexts.every((context) => !canUseAssistantContext(context))).toBe(true);
    expect(JSON.stringify(contexts)).not.toContain('UNSUPPORTED_PAGE');
  });

  it('事件详情页展示六项业务快捷操作，分组为理解事件和调用能力', () => {
    expect(ASSISTANT_INITIAL_QUICK_QUESTIONS).toContain('概括当前事件');
    expect(ASSISTANT_INITIAL_QUICK_QUESTIONS).toContain('查看风险依据');
    expect(ASSISTANT_INITIAL_QUICK_QUESTIONS).toContain('查看处置进展');
    expect(ASSISTANT_INITIAL_QUICK_QUESTIONS).toContain('下一步建议');
    expect(ASSISTANT_INITIAL_QUICK_QUESTIONS).toContain('查找相似案例');
    expect(ASSISTANT_INITIAL_QUICK_QUESTIONS).toContain('生成处置草稿');
    expect(ASSISTANT_INITIAL_QUICK_QUESTIONS).toHaveLength(6);
    expect(ASSISTANT_INITIAL_QUICK_QUESTIONS.every((item) => item.trim().length > 0)).toBe(true);
  });

  it('根据页面和角色生成专属快捷问题并切换资源上下文', () => {
    expect(assistantPageContextForPath('/dashboard').pageType).toBe('DASHBOARD');
    expect(assistantQuickQuestionsForContext(assistantPageContextForPath('/dashboard'), ['MANAGER'])).toContain('生成今日风险简报');
    expect(assistantQuickQuestionsForContext(assistantPageContextForPath('/knowledge-search'))).toContain('查找相关标准操作流程');
    expect(assistantPageContextForPath('/events/EVT-0215NY607ZWV5').resourcePublicId).toBe('EVT-0215NY607ZWV5');
  });

  it('Mock Worker 只在显式 mock 模式启用', () => {
    expect(resolveApiMode('mock')).toBe('mock');
    expect(resolveApiMode('real')).toBe('real');
    expect(shouldEnableMsw('mock')).toBe(true);
    expect(shouldEnableMsw('real')).toBe(false);
  });

  it('真实联调区分登录失效、无权限和资源不存在', () => {
    expect(assistantRequestErrorMessage(new ApiRequestError(401, { code: 'AUTHENTICATION_REQUIRED', message: '请先登录', traceId: 't', timestamp: '', details: [] }, 'failed'))).toContain('重新登录');
    expect(assistantRequestErrorMessage(new ApiRequestError(403, { code: 'ACCESS_DENIED', message: '拒绝', traceId: 't', timestamp: '', details: [] }, 'failed'))).toContain('无权访问');
    expect(assistantRequestErrorMessage(new ApiRequestError(404, { code: 'RESOURCE_NOT_FOUND', message: '不存在', traceId: 't', timestamp: '', details: [] }, 'failed'))).toContain('不存在');
  });

  it('接收事件公共编号并完整返回展示所需字段', async () => {
    const response = await fetch('http://mock.local/api/v1/assistant/chat', {
      method: 'POST', headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ pageType: 'EVENT_DETAIL', resourcePublicId: 'EVT-0215NY607ZWV5', question: '这个事件目前的风险和趋势是什么？' }),
    });
    const body = await response.json();

    expect(response.status).toBe(200);
    expect(body.data).toMatchObject({ answerMode: 'TEMPLATE_FALLBACK', usedTools: ['get_event_context', 'get_latest_risk'] });
    expect(body.data.references[0]).toMatchObject({ referenceType: 'EVENT', resourcePublicId: 'EVT-0215NY607ZWV5' });
    expect(body.data.warnings[0].code).toBe('TEMPLATE_FALLBACK');
    expect(body.data.quickQuestions.length).toBeGreaterThan(0);
    expect(body.data.suggestedActions.every((item: { requiresHumanConfirmation: boolean }) => item.requiresHumanConfirmation)).toBe(true);
  });

  it('非法页面上下文或空公共编号返回明确验证错误', async () => {
    const response = await fetch('http://mock.local/api/v1/assistant/chat', {
      method: 'POST', headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ pageType: 'UNKNOWN_PAGE', resourcePublicId: '', question: '测试' }),
    });

    expect(response.status).toBe(400);
    await expect(response.json()).resolves.toMatchObject({ code: 'VALIDATION_ERROR' });
  });

  it('沿用演示身份的数据范围并拒绝无权事件', async () => {
    setActiveMockPersona('FUNCTIONAL_HANDLER');
    const response = await fetch('http://mock.local/api/v1/assistant/chat', {
      method: 'POST', headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ pageType: 'EVENT_DETAIL', resourcePublicId: 'EVT-0215NY607ZWV5', question: '查看风险' }),
    });

    expect(response.status).toBe(403);
    await expect(response.json()).resolves.toMatchObject({ code: 'ACCESS_DENIED' });
  });
});
