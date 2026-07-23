import { readFileSync } from 'node:fs';
import { setupServer } from 'msw/node';
import { afterAll, afterEach, beforeAll, describe, expect, it } from 'vitest';
import { handlers } from '../mocks/handlers';
import { setActiveMockPersona } from '../mocks/identity';
import { trendDirectionLabel } from '../components/EventTrendPredictionPanel';

const server = setupServer(...handlers);
beforeAll(() => server.listen({ onUnhandledRequest: 'error' }));
afterEach(() => { server.resetHandlers(); setActiveMockPersona('OPINION_MANAGER'); });
afterAll(() => server.close());

describe('趋势预测前后端合同', () => {
  it('timeline 返回60个可追溯时间点和后端更新时间，不暴露内部模拟字段', async () => {
    const response = await fetch('http://mock.local/api/v1/events/EVT-0215NY607ZWV5/metrics/timeline');
    const body = await response.json();
    expect(response.status).toBe(200);
    expect(body.data.points).toHaveLength(60);
    expect(body.data.lastUpdatedAt).toBe(body.data.points.at(-1).time);
    expect(body.data.points[0]).toMatchObject({ likeCount: expect.any(Number), commentCount: expect.any(Number), shareCount: expect.any(Number), viewCount: expect.any(Number) });
    expect(JSON.stringify(body.data)).not.toMatch(/isSimulated|dataVersion|data_version/);
  });

  it('latest prediction 返回概率、独立置信度、原因与数据范围', async () => {
    const response = await fetch('http://mock.local/api/v1/events/EVT-0215NY607ZWV5/prediction/latest');
    const body = await response.json();
    expect(body.data).toMatchObject({ trendDirection: 'RAPID_RISING', escalationProbability: .86, predictionConfidence: .79, predictionWindowHours: 24, snapshotCount: 60 });
    expect(body.data.predictedReasons.length).toBeGreaterThan(0);
    expect(body.data.dataStartTime).not.toBeNull();
    expect(body.data.dataEndTime).not.toBeNull();
  });

  it('相同事件刷新后合同数据保持一致', async () => {
    const url = 'http://mock.local/api/v1/events/EVT-0215NY607ZWV6/metrics/timeline';
    const first = await (await fetch(url)).json(); const second = await (await fetch(url)).json();
    expect(second.data).toEqual(first.data);
  });

  it('六种趋势方向都有明确中文文案', () => {
    expect(trendDirectionLabel).toEqual({ RAPID_RISING: '快速上升', SLOW_RISING: '缓慢上升', STABLE: '平稳', DECREASING: '下降', REBOUNDING: '重新发酵', INSUFFICIENT_DATA: '数据不足' });
  });

  it('组件只消费接口 points，未内置趋势时间序列常量', () => {
    const source = readFileSync(new URL('../components/EventTrendPredictionPanel.tsx', import.meta.url), 'utf8');
    expect(source).toContain('timeline?.points.map');
    expect(source).not.toMatch(/Array\.from\(\{\s*length/);
    expect(source).not.toContain('isSimulated');
    expect(source).not.toContain('dataVersion');
  });
});
