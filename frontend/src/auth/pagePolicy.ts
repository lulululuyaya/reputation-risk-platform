import type { CurrentUser } from '../api/contract';

export function canAccessBusinessPages(user: CurrentUser | undefined) {
  return Boolean(user?.roles.some((role) => !['SYSTEM_ADMIN', 'TECHNICAL_READONLY'].includes(role.roleCode)));
}
