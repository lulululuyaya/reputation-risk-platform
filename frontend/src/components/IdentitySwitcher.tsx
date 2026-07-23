import { useEffect, useState } from 'react';
import { apiMode } from '../api/client';
import { useIdentity } from '../auth/IdentityProvider';
import type { MockPersona, PersonaId } from '../mocks/identity';

export function IdentitySwitcher() {
  const { user, selectPersona } = useIdentity(); const [personas, setPersonas] = useState<MockPersona[]>([]);
  useEffect(() => { void import('../mocks/identity').then((module) => setPersonas(module.mockPersonas)); }, []);
  if (!selectPersona || !user || personas.length === 0) return null;
  const selected = personas.find((item) => item.currentUser.userId === user.userId)?.personaId ?? 'OPINION_MANAGER';
  return <label className="identity-switcher">{apiMode === 'real' ? '演示账号' : '演示身份'}<select value={selected} onChange={(event) => void selectPersona(event.target.value as PersonaId)}>{personas.map((persona) => <option value={persona.personaId} key={persona.personaId}>{persona.label}</option>)}</select></label>;
}
