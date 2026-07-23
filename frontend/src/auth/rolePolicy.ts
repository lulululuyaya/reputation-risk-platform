import type { CurrentUser, RoleCode } from '../api/contract';

export type DemoAction =
  | 'SUBMIT_REVIEW'
  | 'GENERATE_ROUTING'
  | 'CONFIRM_ROUTING'
  | 'CREATE_WORK_ORDER'
  | 'HANDLE_WORK_ORDER'
  | 'GENERATE_KNOWLEDGE'
  | 'REQUEST_WORK_ORDER_CANCELLATION'
  | 'CONFIRM_WORK_ORDER_CANCELLATION'
  | 'OBSERVE_EVENT'
  | 'CLOSE_EVENT'
  | 'RUN_MULTI_AGENT'
  | 'GENERATE_HANDLING_RECOMMENDATION';

const roleSets: Record<DemoAction, RoleCode[]> = {
  SUBMIT_REVIEW: ['OPINION_ANALYST', 'RISK_REVIEWER', 'LEGAL_COMPLIANCE'],
  GENERATE_ROUTING: ['OPINION_ANALYST'],
  CONFIRM_ROUTING: ['OPINION_ANALYST'],
  CREATE_WORK_ORDER: ['OPINION_ANALYST'],
  HANDLE_WORK_ORDER: ['BUSINESS_HANDLER', 'CONSUMER_PROTECTION', 'BRAND_PR', 'MANAGER'],
  GENERATE_KNOWLEDGE: ['BUSINESS_HANDLER', 'CONSUMER_PROTECTION', 'BRAND_PR', 'OPINION_ANALYST', 'MANAGER'],
  REQUEST_WORK_ORDER_CANCELLATION: ['BUSINESS_HANDLER', 'CONSUMER_PROTECTION', 'BRAND_PR', 'OPINION_ANALYST', 'RISK_REVIEWER', 'MANAGER'],
  CONFIRM_WORK_ORDER_CANCELLATION: ['OPINION_ANALYST', 'RISK_REVIEWER', 'MANAGER'],
  OBSERVE_EVENT: ['OPINION_ANALYST', 'MANAGER'],
  CLOSE_EVENT: ['OPINION_ANALYST', 'MANAGER'],
  RUN_MULTI_AGENT: ['OPINION_ANALYST', 'RISK_REVIEWER', 'BUSINESS_HANDLER', 'CONSUMER_PROTECTION', 'BRAND_PR', 'LEGAL_COMPLIANCE', 'MANAGER'],
  GENERATE_HANDLING_RECOMMENDATION: ['OPINION_ANALYST', 'RISK_REVIEWER', 'BUSINESS_HANDLER', 'CONSUMER_PROTECTION', 'BRAND_PR', 'LEGAL_COMPLIANCE', 'MANAGER'],
};

export function hasRole(user: CurrentUser | undefined, roles: RoleCode[]) {
  if (!user) return false;
  return user.roles.some((role) => roles.includes(role.roleCode));
}

export function canUseDemoAction(user: CurrentUser | undefined, action: DemoAction) {
  if (!user || hasRole(user, ['SYSTEM_ADMIN', 'TECHNICAL_READONLY'])) return false;
  return hasRole(user, roleSets[action]);
}

export function demoActionDeniedText(action: DemoAction) {
  switch (action) {
    case 'SUBMIT_REVIEW': return '仅舆情管理岗、风险复核岗或法务合规岗可以提交人工复核。';
    case 'GENERATE_ROUTING':
    case 'CONFIRM_ROUTING': return '仅舆情管理岗可以生成和确认部门路由。';
    case 'CREATE_WORK_ORDER': return '仅舆情管理岗可以按已确认路由创建工单。';
    case 'HANDLE_WORK_ORDER': return '仅主责部门经办岗或管理岗可以处理本部门工单。';
    case 'GENERATE_KNOWLEDGE': return '仅处置经办、舆情管理或管理岗可以沉淀知识候选。';
    case 'REQUEST_WORK_ORDER_CANCELLATION': return '仅工单相关部门、舆情管理岗、风险复核岗或管理岗可以发起取消申请。';
    case 'CONFIRM_WORK_ORDER_CANCELLATION': return '取消申请需由舆情管理岗、风险复核岗或有权部门负责人按原因最终确认。';
    case 'OBSERVE_EVENT':
    case 'CLOSE_EVENT': return '仅舆情管理岗或管理督办岗可以观察、关闭或重开事件。';
    case 'RUN_MULTI_AGENT': return '仅事件负责人、相关处置部门或风险复核岗可以触发事件级多 Agent 研判。';
    case 'GENERATE_HANDLING_RECOMMENDATION': return '仅事件负责人、相关处置部门或风险复核岗可以生成处置建议草稿。';
  }
}
