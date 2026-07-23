import { apiMode } from '../api/client';
import type { CurrentUser } from '../api/contract';
import { useIdentity } from '../auth/IdentityProvider';

export function ScopeContextBar() {
  const { user } = useIdentity();
  if (!user) return null;
  return <div className={`scope-context ${apiMode}`}><strong>{apiMode === 'mock' ? '演示环境 / Mock 数据' : '真实接口 / 演示账号'}</strong><span>当前身份：{user.displayName}（{identityDescription(user)}）</span><span>可查看范围：{scopeDescription(user)}</span></div>;
}

function identityDescription(user: CurrentUser) {
  const roleCodes = user.roles.map((role) => role.roleCode);
  if (roleCodes.includes('OPINION_ANALYST')) return '舆情管理人员';
  if (roleCodes.includes('MANAGER') && user.department) return `${user.department.name}负责人`;
  if (roleCodes.includes('MANAGER')) return '管理督办人员';
  return user.department ? `${user.department.name}经办人员` : '业务经办人员';
}

function scopeDescription(user: CurrentUser) {
  if (user.dataScope.scopeCode === 'GLOBAL') return '全量舆情事项及相关工单';
  const department = user.department?.name ?? '授权部门';
  if (user.dataScope.scopeCode === 'DEPARTMENT_RELATED') return `${department}主责或协同的事项`;
  if (user.dataScope.scopeCode === 'OWN_DEPARTMENT') return `${department}主责的事项及相关工单`;
  return `${department}范围内的只读事项`;
}
