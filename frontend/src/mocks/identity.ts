import type { CurrentUser, Department, RoleCode } from '../api/contract';

export type PersonaId = 'OPINION_MANAGER' | 'FUNCTIONAL_HANDLER' | 'LEGAL_COMPLIANCE' | 'DEPARTMENT_HEAD' | 'MANAGEMENT_SUPERVISOR' | 'OPERATING_HANDLER';

export interface MockPersona { personaId: PersonaId; label: string; currentUser: CurrentUser; organizationCode?: string; }

export const demoPersonaStorageKey = 'sunflower.demo.personaId.v1';

const department = (code: string, name: string): Department => ({ code, name });
const role = (roleCode: RoleCode, name: string) => ({ roleCode, name, permissionCodes: [] });
const viewDetail = { code: 'VIEW_DETAIL' as const, enabled: true, requiredInput: [] };

export const mockPersonas: MockPersona[] = [
  {
    personaId: 'OPINION_MANAGER', label: '舆情管理岗',
    currentUser: { userId: 'USR-OPINION-001', loginName: 'opinion.manager', displayName: '陈舆情', department: department('OU-OPINION-MGMT', '交易及资产风险管理部'), enabled: true, roles: [role('OPINION_ANALYST', '舆情管理岗')], allowedActions: [viewDetail], dataScope: { scopeCode: 'GLOBAL', departmentCodes: ['OU-OPINION-MGMT', 'OU-COLLECTION', 'OU-CONSUMER-PROTECTION', 'OU-DIGITAL-CHANNEL'] } }
  },
  {
    personaId: 'FUNCTIONAL_HANDLER', label: '职能部门经办岗（消保）',
    currentUser: { userId: 'USR-CONSUMER-001', loginName: 'consumer.handler', displayName: '林消保', department: department('OU-CONSUMER-PROTECTION', '消费者权益保护部'), enabled: true, roles: [role('CONSUMER_PROTECTION', '消费者权益保护授权角色'), role('BUSINESS_HANDLER', '职能部门经办岗')], allowedActions: [viewDetail], dataScope: { scopeCode: 'DEPARTMENT_RELATED', departmentCodes: ['OU-CONSUMER-PROTECTION'] } }
  },
  {
    personaId: 'LEGAL_COMPLIANCE', label: '法务合规岗',
    currentUser: { userId: 'USR-LOCAL-LEGAL-001', loginName: 'legal.compliance', displayName: '何合规', department: department('OU-LEGAL-COMPLIANCE', '法务合规部'), enabled: true, roles: [role('LEGAL_COMPLIANCE', '法律合规授权角色')], allowedActions: [viewDetail], dataScope: { scopeCode: 'DEPARTMENT_RELATED', departmentCodes: ['OU-LEGAL-COMPLIANCE'] } }
  },
  {
    personaId: 'DEPARTMENT_HEAD', label: '部门负责人（催收）',
    currentUser: { userId: 'USR-COLLECTION-HEAD-001', loginName: 'collection.head', displayName: '周负责人', department: department('OU-COLLECTION', '催收管理部'), enabled: true, roles: [role('MANAGER', '部门负责人')], allowedActions: [viewDetail], dataScope: { scopeCode: 'DEPARTMENT_RELATED', departmentCodes: ['OU-COLLECTION'] } }
  },
  {
    personaId: 'MANAGEMENT_SUPERVISOR', label: '管理督办岗',
    currentUser: { userId: 'USR-MANAGEMENT-001', loginName: 'management.supervisor', displayName: '吴督办', department: null, enabled: true, roles: [role('MANAGER', '管理督办岗')], allowedActions: [viewDetail], dataScope: { scopeCode: 'GLOBAL', departmentCodes: [] } }
  },
  {
    personaId: 'OPERATING_HANDLER', label: '经营机构经办岗（Mock 扩展）', organizationCode: 'BRANCH-SH-CARD',
    currentUser: { userId: 'USR-OPERATING-001', loginName: 'operating.handler', displayName: '沈机构', department: department('OU-DIGITAL-CHANNEL', '数字渠道部'), enabled: true, roles: [role('BUSINESS_HANDLER', '经营机构经办岗')], allowedActions: [viewDetail], dataScope: { scopeCode: 'OWN_DEPARTMENT', departmentCodes: ['OU-DIGITAL-CHANNEL'] } }
  }
];

function storedPersonaId(): PersonaId {
  if (typeof window === 'undefined') return 'OPINION_MANAGER';
  const value = window.localStorage.getItem(demoPersonaStorageKey);
  return mockPersonas.some((persona) => persona.personaId === value) ? value as PersonaId : 'OPINION_MANAGER';
}

let activePersonaId: PersonaId = storedPersonaId();
export const getActiveMockPersona = () => mockPersonas.find((item) => item.personaId === activePersonaId)!;
export const setActiveMockPersona = (personaId: PersonaId) => {
  activePersonaId = personaId;
  if (typeof window !== 'undefined') window.localStorage.setItem(demoPersonaStorageKey, personaId);
};
