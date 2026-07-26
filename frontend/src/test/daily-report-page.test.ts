import { describe, expect, it } from 'vitest';
import type { CurrentUser } from '../api/contract';
import { canManageDailyReport, dailyReportActionState, dailyReportPermissionDebug, formatReportTime, generationModeLabel, normalizedDailyReportRoles, pdfErrorLabel, pdfStatusLabel, reportErrorMessage, reportStatusLabel } from '../pages/DailyReportsPage';

const currentUser = (extra: Partial<CurrentUser> = {}): CurrentUser => ({
  userId: 'USR-TEST',
  loginName: 'test.user',
  displayName: '测试用户',
  department: null,
  enabled: true,
  roles: [{ roleCode: 'MANAGER', name: '管理督办岗', permissionCodes: [] }],
  allowedActions: [],
  dataScope: { scopeCode: 'GLOBAL', departmentCodes: [] },
  ...extra,
});

const manager = (extra: Partial<CurrentUser> = {}) => currentUser(extra);

describe('daily report generation controls', () => {
  it('shows generation permission for global manager even when the list is empty', () => {
    expect(canManageDailyReport(manager())).toBe(true);
    const yesterday = new Date(Date.now() - 86400000).toISOString().slice(0, 10);
    expect(dailyReportActionState(manager(), yesterday, false).canGenerate).toBe(true);
  });
  it('hides generation for department users and non-management roles', () => {
    expect(canManageDailyReport(manager({ dataScope: { scopeCode: 'DEPARTMENT_RELATED', departmentCodes: ['CREDIT_RISK'] } }))).toBe(false);
    expect(canManageDailyReport(currentUser({ dataScope: { scopeCode: 'GLOBAL', departmentCodes: [] }, roles: [{ roleCode: 'OPINION_ANALYST', name: '舆情管理岗', permissionCodes: [] }] }))).toBe(false);
  });
  it('uses the real current-user structure and still tolerates ROLE_ prefixed role codes', () => {
    const prefixed = currentUser({ roles: [{ roleCode: 'ROLE_SYSTEM_ADMIN' as any, name: '系统管理员', permissionCodes: [] }] });
    expect(normalizedDailyReportRoles(prefixed)).toEqual(['SYSTEM_ADMIN']);
    expect(canManageDailyReport(currentUser({ roles: [{ roleCode: 'MANAGER', name: '管理督办岗', permissionCodes: [] }] }))).toBe(true);
  });
  it('exposes permission diagnostics for development debugging', () => {
    expect(dailyReportPermissionDebug(currentUser({ dataScope: { scopeCode: 'READ_ONLY', departmentCodes: [] }, roles: [{ roleCode: 'SYSTEM_ADMIN', name: '系统管理员', permissionCodes: [] }] }))).toMatchObject({
      normalizedRoles: ['SYSTEM_ADMIN'],
      normalizedAuthorities: [],
      normalizedDataScope: 'READ_ONLY',
      hasManagerRole: true,
      hasGlobalScope: false,
      canGenerateDailyReport: false,
    });
  });
  it('requires a past explicit report date and prevents duplicate clicks while loading', () => {
    expect(dailyReportActionState(manager(), '', false).canGenerate).toBe(false);
    expect(dailyReportActionState(manager(), '2999-01-01', false).canGenerate).toBe(false);
    const yesterday = new Date(Date.now() - 86400000).toISOString().slice(0, 10);
    expect(dailyReportActionState(manager(), yesterday, true)).toMatchObject({ canGenerate: false, label: '生成中…' });
  });
  it('maps 401, 403, duplicate and validation failures to clear messages', () => {
    expect(reportErrorMessage({ status: 401, message: 'x' } as any)).toContain('登录');
    expect(reportErrorMessage({ status: 403, message: 'x' } as any)).toContain('权限');
    expect(reportErrorMessage({ status: 409, message: 'x' } as any)).toContain('已存在');
    expect(reportErrorMessage({ status: 400, message: 'x' } as any)).toContain('过去日期');
  });
  it('maps technical status and PDF failure codes to Chinese labels', () => {
    expect(reportStatusLabel('GENERATED_WITH_FALLBACK')).toBe('模板降级生成');
    expect(generationModeLabel('MODEL')).toBe('AI辅助生成');
    expect(pdfStatusLabel('FAILED')).toBe('PDF生成失败');
    expect(pdfErrorLabel('PDF_FONT_UNAVAILABLE')).toContain('中文字体');
    expect(pdfErrorLabel('UNKNOWN')).toContain('后端日志');
    expect(formatReportTime('2026-07-25T07:30:00.123+08:00')).toMatch(/2026-07-25 07:30/);
  });
});
