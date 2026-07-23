import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, describe, expect, it } from 'vitest';
import { handlers } from '../mocks/handlers';
import { setActiveMockPersona } from '../mocks/identity';

const server = setupServer(...handlers);
beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
afterEach(() => { server.resetHandlers(); setActiveMockPersona('OPINION_MANAGER'); });
afterAll(() => server.close());

describe('工单派发消息 Mock 合同', () => {
  it('只返回当前用户的消息，标记已读幂等且全部已读不影响其他账户', async () => {
    setActiveMockPersona('FUNCTIONAL_HANDLER');
    const list = await fetch('http://mock.local/api/v1/notifications').then(response => response.json());
    expect(list.data.items.length).toBe(2);
    const code = list.data.items[0].notification_code;
    await fetch(`http://mock.local/api/v1/notifications/${code}/read`, { method: 'PATCH' });
    await fetch(`http://mock.local/api/v1/notifications/${code}/read`, { method: 'PATCH' });
    expect((await fetch('http://mock.local/api/v1/notifications/unread-count').then(response => response.json())).data.unreadCount).toBe(1);
    await fetch('http://mock.local/api/v1/notifications/read-all', { method: 'POST' });
    expect((await fetch('http://mock.local/api/v1/notifications/unread-count').then(response => response.json())).data.unreadCount).toBe(0);

    setActiveMockPersona('LEGAL_COMPLIANCE');
    expect((await fetch('http://mock.local/api/v1/notifications/unread-count').then(response => response.json())).data.unreadCount).toBe(0);
  });

  it('接口没有 userId 查询参数，通知类型仅包含首次和重新派发', async () => {
    setActiveMockPersona('FUNCTIONAL_HANDLER');
    const response = await fetch('http://mock.local/api/v1/notifications?userId=someone-else');
    const body = await response.json();
    expect(body.data.items.every((item: { notification_type: string }) => ['WORK_ORDER_ASSIGNED', 'WORK_ORDER_REASSIGNED'].includes(item.notification_type))).toBe(true);
  });
});
