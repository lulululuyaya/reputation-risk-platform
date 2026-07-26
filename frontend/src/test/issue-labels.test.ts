import { describe, expect, it } from 'vitest';
import { assistantAnswerModeLabel, businessCategoryDisplayLabel, commonCodeLabel, dataScopeLabel, issueDisplayLabel, issueLabel, issueOptions, notificationReadStatusLabel, notificationTypeLabel } from '../ui/labels';

describe('业务事件分类展示', () => {
  it('使用业务字典中的全部三十个事件分类', () => {
    expect(issueOptions).toHaveLength(30);
    expect(issueLabel('ISSUE_05')).toBe('分期手续费');
    expect(issueDisplayLabel('ISSUE_24')).toBe('阳光生活 APP 故障');
  });

  it('兼容旧 Mock 编码且不向用户展示技术编码', () => {
    expect(issueDisplayLabel('CREDIT_REPORT_DISPUTE')).toBe('征信记录争议');
    expect(issueDisplayLabel('UNKNOWN_ISSUE')).toBe('待确认分类');
    expect(issueDisplayLabel(null)).toBe('待人工确认');
    expect(businessCategoryDisplayLabel('COLLECTION_METHOD')).toBe('催收方式');
    expect(businessCategoryDisplayLabel(null)).toBe('待人工确认');
  });

  it('统一翻译常见英文枚举、状态码和通知类型', () => {
    expect(dataScopeLabel('GLOBAL')).toBe('全局');
    expect(commonCodeLabel('URGENT')).toBe('紧急');
    expect(commonCodeLabel('PINNED_DEMO_CHAIN')).toBe('重点演示闭环');
    expect(commonCodeLabel('PENDING_REVIEW')).toBe('待人工复核');
    expect(commonCodeLabel('INSUFFICIENT_DATA')).toBe('数据不足');
    expect(notificationReadStatusLabel('UNREAD')).toBe('未读');
    expect(notificationTypeLabel('WORK_ORDER_REASSIGNED')).toBe('重新派发');
    expect(assistantAnswerModeLabel('TEMPLATE_FALLBACK')).toBe('规则辅助结果');
  });
});
