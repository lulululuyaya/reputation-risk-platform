import { getData, postData } from './client';
import type { CurrentUser } from './contract';

const tokenKey = 'sunflower.local-auth.access-token.v1';

export const localAuth = {
  get token() { return window.localStorage.getItem(tokenKey); },
  setToken(token: string) { window.localStorage.setItem(tokenKey, token); },
  clearToken() { window.localStorage.removeItem(tokenKey); },
  login: (loginName: string, password: string) => postData<LoginResponse, LoginRequest>('/auth/login', { loginName, password }),
  demoAccounts: () => getData<DemoAccount[]>('/auth/demo-accounts'),
};

export interface LoginRequest { loginName: string; password: string; }
export interface LoginResponse { accessToken: string; tokenType: 'Bearer'; expiresAt: string; user: CurrentUser; }
export interface DemoAccount { loginName: string; displayName: string; department: { code: string; name: string } | null; roleNames: string[]; }
