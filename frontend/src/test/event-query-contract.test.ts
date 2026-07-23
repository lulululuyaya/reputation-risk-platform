import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, describe, expect, it } from 'vitest';
import { handlers, canViewEvent, canViewWorkOrder } from '../mocks/handlers';
import { eventContents, eventDetails, workOrders } from '../mocks/data';
import { mockPersonas, setActiveMockPersona } from '../mocks/identity';
import { normalizedEventContentsQuery, normalizedEventListQuery } from '../api/events';
import { ApiRequestError, isAccessDenied, isAuthenticationRequired, isInternalError, isNotFound } from '../api/client';

const server = setupServer(...handlers);
beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
afterEach(() => { server.resetHandlers(); setActiveMockPersona('OPINION_MANAGER'); });
afterAll(() => server.close());

describe('M3-B3 事件查询 Mock 合同', () => {
  it('列表使用正式信封、正式查询参数，并且不暴露旧事件字段', async () => {
    const response = await fetch('http://mock.local/api/v1/events?pageNo=1&pageSize=20&status=ANALYZED&sortBy=lastPublishedAt&sortDirection=DESC');
    const body = await response.json();
    expect(response.status).toBe(200);
    expect(body.data.items[0]).toMatchObject({ eventId: 'EVT-0215NY607ZWV5', eventCode: 'EVT-0215NY607ZWV5', status: 'ANALYZED', contentCount: 2 });
    expect(body.data.items[0]).not.toHaveProperty('statusCode');
  });

  it('双成员事件通过正式成员接口返回公共舆情编号', async () => {
    const response = await fetch('http://mock.local/api/v1/events/EVT-0215NY607ZWV5/contents?pageNo=1&pageSize=20&sortBy=publishedAt&sortDirection=ASC');
    const body = await response.json();
    expect(response.status).toBe(200);
    expect(body.data.items.map((item: { contentId: string }) => item.contentId)).toEqual(['OPN-FINANCE_OBSERVER-0215NY603ZW5M', 'OPN-NATION_12315-0215NY603ZW5P']);
    expect(body.data.items.every((item: { relationType: string }) => item.relationType === 'PRIMARY_CONTENT')).toBe(true);
  });

  it('未命中有效 LLM 研判时保持 null，不回退到其他结论', () => {
    expect(eventContents['EVT-0215NY607ZWV6'][0].latestAnalysis).toBeNull();
    expect(eventContents['EVT-0215NY607ZWV6'][0].currentRiskLevel).toBeNull();
  });

  it('只发送合同允许的非空查询参数，并补齐合同默认分页和排序', () => {
    expect(normalizedEventListQuery({ keyword: ' ', pageNo: -1, pageSize: 101, status: 'INVALID' as never, sortBy: 'INVALID' as never })).toEqual({ pageNo: 1, pageSize: 20, sentimentScope: 'NEGATIVE', sortBy: 'lastPublishedAt', sortDirection: 'DESC' });
    expect(normalizedEventContentsQuery({ pageNo: 2, pageSize: 10, sortBy: 'currentRiskLevel', sortDirection: 'DESC' })).toEqual({ pageNo: 2, pageSize: 10, sortBy: 'currentRiskLevel', sortDirection: 'DESC' });
  });

  it('统一识别 ErrorEnvelope 的认证、权限、未找到和数据异常状态', () => {
    const response = (code: 'AUTHENTICATION_REQUIRED' | 'ACCESS_DENIED' | 'RESOURCE_NOT_FOUND' | 'INTERNAL_ERROR') => ({ code, message: '错误', traceId: 'trc', timestamp: '2026-07-21T10:00:00.000+08:00' });
    expect(isAuthenticationRequired(new ApiRequestError(401, response('AUTHENTICATION_REQUIRED'), '错误'))).toBe(true);
    expect(isAccessDenied(new ApiRequestError(403, response('ACCESS_DENIED'), '错误'))).toBe(true);
    expect(isNotFound(new ApiRequestError(404, response('RESOURCE_NOT_FOUND'), '错误'))).toBe(true);
    expect(isInternalError(new ApiRequestError(500, response('INTERNAL_ERROR'), '错误'))).toBe(true);
  });

  it('事件详情同时提供核心舆情统计和整体关联统计', () => {
    expect(eventDetails[0].memberContentStats).toMatchObject({
      primaryContentCount: 2,
      platformCount: 2,
      allRelatedContentCount: 4,
      allRelatedPlatformCount: 3,
      allRelatedPublisherCount: 3,
    });
  });

  it('部门范围外返回正式 403 ErrorEnvelope', async () => {
    setActiveMockPersona('FUNCTIONAL_HANDLER');
    const response = await fetch('http://mock.local/api/v1/events/EVT-0215NY607ZWV5');
    expect(response.status).toBe(403);
    await expect(response.json()).resolves.toMatchObject({ code: 'ACCESS_DENIED' });
  });

  it('仅以正式 primaryDepartment 做 Mock 可见性判断', () => {
    const handler = mockPersonas.find((persona) => persona.personaId === 'FUNCTIONAL_HANDLER')!;
    const global = mockPersonas.find((persona) => persona.personaId === 'OPINION_MANAGER')!;
    expect(canViewEvent(handler, eventDetails[1])).toBe(true);
    expect(canViewEvent(handler, eventDetails[0])).toBe(false);
    expect(canViewEvent(global, eventDetails[0])).toBe(true);
    expect(canViewWorkOrder(handler, workOrders[1])).toBe(true);
  });
});
