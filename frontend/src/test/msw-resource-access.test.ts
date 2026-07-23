import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, describe, expect, it } from 'vitest';
import { handlers } from '../mocks/handlers';
import { setActiveMockPersona } from '../mocks/identity';

const server = setupServer(...handlers);

beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
afterEach(() => {
  server.resetHandlers();
  setActiveMockPersona('OPINION_MANAGER');
});
afterAll(() => server.close());

describe('MSW 资源级权限与并发冲突', () => {
  it('部门范围外的事件详情返回 403 ACCESS_DENIED，而非由页面猜测权限', async () => {
    setActiveMockPersona('FUNCTIONAL_HANDLER');
    const response = await fetch('http://mock.local/api/v1/events/EVT-0215NY607ZWV5');

    expect(response.status).toBe(403);
    await expect(response.json()).resolves.toMatchObject({ code: 'ACCESS_DENIED' });
  });

  it('不存在的事件返回 404 RESOURCE_NOT_FOUND', async () => {
    const response = await fetch('http://mock.local/api/v1/events/999999');
    expect(response.status).toBe(404);
    await expect(response.json()).resolves.toMatchObject({ code: 'RESOURCE_NOT_FOUND' });
  });
});
