import { describe, expect, it } from 'vitest';
import { canExecuteAction, canShowAction, getDisabledReason, getRequiredInputs } from '../auth/actionPolicy';

describe('统一动作策略层', () => {
  it('隐藏资源未下发的动作，不会默认启用', () => {
    const resource = { allowedActions: [{ code: 'SUBMIT_REVIEW' as const, enabled: true, requiredInput: [] }] };
    expect(canShowAction(resource, 'REJECT_WORK_ORDER')).toBe(false);
    expect(canExecuteAction(resource, 'REJECT_WORK_ORDER')).toBe(false);
  });

  it('集中返回禁用原因与 requiredInput', () => {
    const resource = { allowedActions: [{ code: 'SUBMIT_REVIEW' as const, enabled: false, disabledReasonCode: 'VERSION_STALE' as const, requiredInput: ['reason'] }] };
    const action = resource.allowedActions[0];
    expect(getDisabledReason(action)).toBe('数据已更新，请刷新后重新操作');
    expect(getRequiredInputs(action)).toEqual(['reason']);
  });
});
