import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, describe, expect, it } from 'vitest';
import { handlers } from '../mocks/handlers';
import { setActiveMockPersona } from '../mocks/identity';

const server = setupServer(...handlers);
beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
afterEach(() => { server.resetHandlers(); setActiveMockPersona('OPINION_MANAGER'); });
afterAll(() => server.close());

describe('舆情看板 Mock 接口合同', () => {
  it('总览和工作流接口与 DashboardPage 的请求地址及数据结构一致', async () => {
    const [dashboardResponse, workflowResponse] = await Promise.all([
      fetch('http://mock.local/api/v1/dashboard/demo-overview'),
      fetch('http://mock.local/api/v1/events/workflow-summaries'),
    ]);

    expect(dashboardResponse.status).toBe(200);
    await expect(dashboardResponse.json()).resolves.toMatchObject({ code: 'SUCCESS', data: { events: { totalEvents: 4 }, risks: { mediumRiskEvents: 1 }, workOrders: { inProgressWorkOrders: 1 } } });
    expect(workflowResponse.status).toBe(200);
    const workflow = await workflowResponse.json();
    expect(workflow.code).toBe('SUCCESS');
    expect(workflow.data).toEqual(expect.arrayContaining([expect.objectContaining({ eventId: 'EVT-0215NY607ZWV5', workOrderStatus: 'ASSIGNED' })]));
  });

  it('管理 Dashboard 聚合接口返回完整趋势桶和数据范围', async () => {
    const response = await fetch('http://mock.local/api/v1/dashboard/management-overview');
    expect(response.status).toBe(200);
    const body = await response.json();
    expect(body.data.metrics).toEqual(expect.objectContaining({ criticalEvents: expect.any(Number), potentialCriticalEvents: expect.any(Number), overdueWorkOrders: expect.any(Number) }));
    expect(body.data.riskTrend24h).toHaveLength(24);
    expect(body.data.scope).toEqual(expect.objectContaining({ scopeCode: expect.any(String), departmentCodes: expect.any(Array) }));
  });
});
