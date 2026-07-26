import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, expect, it } from 'vitest';
import { navigationGroups } from '../ui/navigation';
import { AiJointAssessmentErrorBoundary, normalizeStringArray } from '../components/AiJointAssessment';

const source = (path: string) => readFileSync(resolve(process.cwd(), path), 'utf8');

describe('AI 业务展示合同', () => {
  it('Dashboard 使用管理督办信息架构，而不渲染运行监控', () => {
    const dashboard = source('src/pages/DashboardPage.tsx');
    expect(dashboard).not.toContain('agentOverview()');
    expect(dashboard).not.toContain('多智能体运行中心');
    expect(dashboard).not.toContain('最近智能体运行');
    expect(dashboard).toContain('舆情态势总览');
    expect(dashboard).toContain('更新态势数据');
    expect(dashboard).toContain('全局风险结构');
    expect(dashboard).toContain('重大风险事件');
    expect(dashboard).toContain('潜在重大风险');
    expect(dashboard).toContain('待办与异常流程');
    expect(dashboard).toContain('工单督办情况');
    expect(dashboard).toContain('dataScopeLabel(data.scope.scopeCode)');
    expect(dashboard).toContain("codeLabel(String(event.workflowStatus ?? ''))");
  });

  it('事件详情使用联合研判的四个业务维度，不渲染运行字段', () => {
    const detail = source('src/pages/EventDetailPage.tsx');
    const assessment = source('src/components/AiJointAssessment.tsx');
    expect(detail).toContain('<AiJointAssessment eventId={eventId} />');
    expect(detail).toContain('AiJointAssessmentErrorBoundary');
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

  it('业务页面不再直接向用户展示常见技术代码', () => {
    const notifications = source('src/pages/NotificationsPage.tsx');
    const candidates = source('src/pages/KnowledgeCandidatesPage.tsx');
    const opinion = source('src/pages/OpinionDetailPage.tsx');
    const assistant = source('src/components/AssistantLauncher.tsx');
    expect(notifications).toContain("notificationTypeLabel('WORK_ORDER_ASSIGNED')");
    expect(notifications).toContain("notificationReadStatusLabel('UNREAD')");
    expect(candidates).toContain('businessCategoryDisplayLabel(item.businessCategoryCode)');
    expect(opinion).toContain('businessCategoryDisplayLabel(detail.businessCategoryCode)');
    expect(assistant).toContain('assistantAnswerModeLabel(response.answerMode)');
  });

  it('AiJointAssessment 由错误边界保护，不会因数据异常白屏', () => {
    const detail = source('src/pages/EventDetailPage.tsx');
    expect(detail).toContain('AiJointAssessmentErrorBoundary');
  });
});

describe('normalizeStringArray 数据规范化', () => {
  it('null 和 undefined 返回空数组', () => {
    expect(normalizeStringArray(null)).toEqual([]);
    expect(normalizeStringArray(undefined)).toEqual([]);
  });

  it('标准 string[] 原样返回', () => {
    expect(normalizeStringArray(['信用卡中心', '消费者权益保护部'])).toEqual(['信用卡中心', '消费者权益保护部']);
    expect(normalizeStringArray([])).toEqual([]);
  });

  it('逗号分隔字符串解析为数组', () => {
    expect(normalizeStringArray('信用卡中心,消费者权益保护部')).toEqual(['信用卡中心', '消费者权益保护部']);
    expect(normalizeStringArray('信用卡中心, 消费者权益保护部')).toEqual(['信用卡中心', '消费者权益保护部']);
  });

  it('单个字符串包装为单元素数组', () => {
    expect(normalizeStringArray('信用卡中心')).toEqual(['信用卡中心']);
  });

  it('JSON 数组字符串解析为数组', () => {
    expect(normalizeStringArray('["信用卡中心","消费者权益保护部"]')).toEqual(['信用卡中心', '消费者权益保护部']);
  });

  it('空字符串返回空数组', () => {
    expect(normalizeStringArray('')).toEqual([]);
    expect(normalizeStringArray('  ')).toEqual([]);
  });

  it('带有 code 字段的对象提取 code', () => {
    expect(normalizeStringArray({ code: 'OU-CONSUMER-PROTECTION', name: '消费者权益保护部' })).toEqual(['OU-CONSUMER-PROTECTION']);
    expect(normalizeStringArray({ name: '消费者权益保护部' })).toEqual(['消费者权益保护部']);
  });

  it('其他类型返回空数组而不崩溃', () => {
    expect(normalizeStringArray(123)).toEqual([]);
    expect(normalizeStringArray(true)).toEqual([]);
    expect(normalizeStringArray({})).toEqual([]);
  });
});

describe('AiJointAssessmentErrorBoundary 错误边界', () => {
  it('错误边界暴露静态 getDerivedStateFromError', () => {
    expect(AiJointAssessmentErrorBoundary).toBeDefined();
    expect(typeof AiJointAssessmentErrorBoundary.getDerivedStateFromError).toBe('function');
  });
});
