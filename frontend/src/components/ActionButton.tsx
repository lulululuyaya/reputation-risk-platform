import type { ButtonHTMLAttributes } from 'react';
import { canShowAction, getAction, getDisabledReason, type ActionResource } from '../auth/actionPolicy';
import type { ActionCode } from '../api/contract';

interface Props extends Omit<ButtonHTMLAttributes<HTMLButtonElement>, 'resource'> { resource: ActionResource; actionCode: ActionCode; }

export function ActionButton({ resource, actionCode, children, ...props }: Props) {
  if (!canShowAction(resource, actionCode)) return null;
  const action = getAction(resource, actionCode);
  return <button {...props} disabled={!action?.enabled || props.disabled} title={getDisabledReason(action)}>{children}</button>;
}
