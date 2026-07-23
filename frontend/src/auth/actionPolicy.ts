import type { ActionCode, AllowedAction } from '../api/contract';

export interface ActionResource { allowedActions: AllowedAction[]; }

const disabledReasonMessages = {
  MISSING_PERMISSION: '当前身份没有该操作权限',
  INVALID_RESOURCE_STATE: '当前资源状态不允许执行该操作',
  MISSING_REVIEW: '请先完成人工复核',
  MISSING_ROUTING: '请先确认责任部门',
  OPEN_WORK_ORDERS: '仍有未关闭工单',
  VERSION_STALE: '数据已更新，请刷新后重新操作',
  OUT_OF_SCOPE: '该资源不在当前数据范围内',
} as const;

export function getAction(resource: ActionResource, actionCode: ActionCode) { return resource.allowedActions.find((action) => action.code === actionCode); }
export function canShowAction(resource: ActionResource, actionCode: ActionCode) { return getAction(resource, actionCode) !== undefined; }
export function canExecuteAction(resource: ActionResource, actionCode: ActionCode) { return getAction(resource, actionCode)?.enabled === true; }
export function getDisabledReason(action: AllowedAction | undefined) { return action?.enabled ? undefined : action?.disabledReasonCode ? disabledReasonMessages[action.disabledReasonCode] : '当前不可操作'; }
export function getRequiredInputs(action: AllowedAction | undefined) { return action?.requiredInput ?? []; }
export function validateRequiredInputs(action: AllowedAction | undefined, values: Record<string, unknown>) {
  return getRequiredInputs(action).filter((input) => values[input] === undefined || values[input] === null || values[input] === '');
}
