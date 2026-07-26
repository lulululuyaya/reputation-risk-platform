import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { identityApi } from '../api/identity';
import { apiMode, authenticationExpiredEvent, isAccessDenied, isAuthenticationRequired } from '../api/client';
import { localAuth } from '../api/local-auth';
import type { CurrentUser } from '../api/contract';
import type { PersonaId } from '../mocks/identity';

interface IdentityContextValue {
  user: CurrentUser | undefined;
  loading: boolean;
  error: string | undefined;
  refresh: () => Promise<void>;
  selectPersona: ((personaId: PersonaId) => Promise<void>) | undefined;
  login: ((loginName: string, password: string) => Promise<void>) | undefined;
  logout: () => void;
}

const IdentityContext = createContext<IdentityContextValue | undefined>(undefined);

export function IdentityProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CurrentUser>(); const [loading, setLoading] = useState(true); const [error, setError] = useState<string>();
  const refresh = useCallback(async () => {
    if (apiMode === 'real' && !localAuth.token) { setUser(undefined); setError(undefined); setLoading(false); return; }
    setLoading(true); setError(undefined);
    try {
      setUser(await identityApi.getMe());
    } catch (reason) {
      if (apiMode === 'real' && isAuthenticationRequired(reason)) { localAuth.clearToken(); setUser(undefined); }
      else setError(isAccessDenied(reason) ? '当前身份没有访问该系统页面的权限。' : (reason instanceof Error ? reason.message : '身份信息加载失败'));
    } finally { setLoading(false); }
  }, []);
  useEffect(() => { void refresh(); }, [refresh]);
  useEffect(() => {
    if (apiMode !== 'real') return;
    const expire = () => { localAuth.clearToken(); setUser(undefined); setError(undefined); setLoading(false); };
    window.addEventListener(authenticationExpiredEvent, expire);
    return () => window.removeEventListener(authenticationExpiredEvent, expire);
  }, []);
  const selectPersona = apiMode === 'mock' ? async (personaId: PersonaId) => { const { setActiveMockPersona } = await import('../mocks/identity'); setActiveMockPersona(personaId); await refresh(); } : undefined;
  const login = apiMode === 'real' ? async (loginName: string, password: string) => {
    // A real-account switch must not retain the previous identity while the
    // new token and /me response are being loaded.
    localAuth.clearToken();
    setUser(undefined);
    setError(undefined);
    const result = await localAuth.login(loginName, password);
    localAuth.setToken(result.accessToken);
    await refresh();
  } : undefined;
  const logout = useCallback(() => { if (apiMode === 'real') localAuth.clearToken(); setUser(undefined); setError(undefined); }, []);
  const value = useMemo(() => ({ user, loading, error, refresh, selectPersona, login, logout }), [user, loading, error, refresh, selectPersona, login, logout]);
  return <IdentityContext.Provider value={value}>{children}</IdentityContext.Provider>;
}

export function useIdentity() {
  const value = useContext(IdentityContext);
  if (!value) throw new Error('IdentityProvider is required');
  return value;
}
