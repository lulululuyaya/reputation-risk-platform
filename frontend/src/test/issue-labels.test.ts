import { describe, expect, it } from 'vitest';
import { businessCategoryDisplayLabel, issueDisplayLabel, issueLabel, issueOptions } from '../ui/labels';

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
});
