import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import { navigationGroups } from '../ui/navigation';

const source = (path: string) => readFileSync(resolve(process.cwd(), path), 'utf8');

describe('AI 业务展示合同', () => {
  it('Dashboard 展示风险发现，而不请求或渲染运行监控', () => {
    const dashboard = source('src/pages/DashboardPage.tsx');
    const discovery = source('src/components/AiRiskDiscoveryPanel.tsx');
    expect(dashboard).not.toContain('agentOverview()');
    expect(dashboard).not.toContain('多智能体运行中心');
    expect(dashboard).not.toContain('最近智能体运行');
    expect(discovery).toContain('AI 智能体风险发现');
    expect(discovery).toContain('potentialRiskLevel=CRITICAL');
    expect(discovery).toContain('status=REVIEW');
    expect(discovery).toContain('查看事件');
  });

  it('事件详情使用联合研判的四个业务维度，不渲染运行字段', () => {
    const detail = source('src/pages/EventDetailPage.tsx');
    const assessment = source('src/components/AiJointAssessment.tsx');
    expect(detail).toContain('<AiJointAssessment eventId={eventId} />');
    expect(assessment).toContain('AI 联合研判');
    expect(assessment).toContain('诉求识别');
    expect(assessment).toContain('风险研判');
    expect(assessment).toContain('部门建议');
    expect(assessment).toContain('处置建议');
    for (const field of ['modelName', 'latencyMs', 'promptVersion', 'schemaVersion', 'retryCount', 'executionMode']) expect(assessment).not.toContain(field);
  });

  it('降级结果只使用业务提示，并保留人工确认与草稿操作', () => {
    const assessment = source('src/components/AiJointAssessment.tsx');
    const detail = source('src/pages/EventDetailPage.tsx');
    expect(assessment).toContain('当前部分建议由规则辅助生成，需要人工重点核验。');
    expect(assessment).toContain('采纳建议并生成工单草稿');
    expect(detail).toContain('部分采纳并生成工单草稿');
    expect(detail).toContain('不采纳');
    expect(detail).not.toContain('耗时 {agent.');
    expect(detail).not.toContain('生成方式：');
    expect(detail).not.toContain('检索方式：');
  });

  it('导航中不存在 Agent 技术监控入口', () => {
    expect(navigationGroups.flatMap((group) => group.items).some((item) => /agent|智能体运行|运行中心/i.test(item.label))).toBe(false);
  });
});
