import axios from 'axios';
import type { ApiEnvelope, ErrorEnvelope } from './contract';

export type ApiMode = 'mock' | 'real';
export const resolveApiMode = (value: unknown): ApiMode => value === 'real' ? 'real' : 'mock';
export const shouldEnableMsw = (mode: ApiMode) => mode === 'mock';
export const apiMode = resolveApiMode(import.meta.env.VITE_API_MODE);
export const apiClient = axios.create({ baseURL: import.meta.env.VITE_API_BASE_URL ?? '/api/v1', timeout: 10000 });

const localAuthTokenKey = 'sunflower.local-auth.access-token.v1';
export const authenticationExpiredEvent = 'sunflower:authentication-expired';

// 真实模式只携带后端签发的 JWT；不再接受或发送前端 personaId。
apiClient.interceptors.request.use((config) => {
  if (apiMode !== 'real' || typeof window === 'undefined') return config;
  const token = window.localStorage.getItem(localAuthTokenKey);
  if (token) config.headers.set('Authorization', `Bearer ${token}`);
  return config;
});

apiClient.interceptors.response.use((response) => response, (error) => {
  if (apiMode === 'real' && typeof window !== 'undefined' && error?.response?.status === 401) {
    window.localStorage.removeItem(localAuthTokenKey);
    window.dispatchEvent(new Event(authenticationExpiredEvent));
  }
  return Promise.reject(error);
});

export class ApiRequestError extends Error {
  constructor(public readonly status: number | undefined, public readonly response: ErrorEnvelope | undefined, fallback: string) { super(response?.message ?? fallback); }
  get code() { return this.response?.code; }
}

function toRequestError(error: unknown): ApiRequestError {
  if (axios.isAxiosError<ErrorEnvelope>(error)) {
    const fallback = error.code === 'ERR_NETWORK' ? '网络连接失败，请确认前端与后端服务均已启动。'
      : error.code === 'ECONNABORTED' ? '请求超时，请稍后重试。'
        : error.message === 'Network Error' ? '网络连接失败，请确认前端与后端服务均已启动。'
          : error.response ? `HTTP ${error.response.status}: ${error.response.statusText || '接口请求失败'}` : '请求失败，请稍后重试。';
    return new ApiRequestError(error.response?.status, error.response?.data, fallback);
  }
  return new ApiRequestError(undefined, undefined, error instanceof Error ? error.message : '请求失败');
}

export const isAccessDenied = (error: unknown) => error instanceof ApiRequestError && (error.status === 403 || error.code === 'ACCESS_DENIED');
export const isAuthenticationRequired = (error: unknown) => error instanceof ApiRequestError && (error.status === 401 || error.code === 'AUTHENTICATION_REQUIRED');
export const isNotFound = (error: unknown) => error instanceof ApiRequestError && (error.status === 404 || error.code === 'RESOURCE_NOT_FOUND');
export const isInternalError = (error: unknown) => error instanceof ApiRequestError && (error.status === 500 || error.code === 'INTERNAL_ERROR');
export const isVersionConflict = (error: unknown) => error instanceof ApiRequestError && (error.status === 409 || error.code === 'VERSION_CONFLICT');
export const isAssistantUnavailable = (error: unknown) => error instanceof ApiRequestError && (error.status === 503 || error.code === 'DEPENDENCY_UNAVAILABLE');

export async function getData<T>(path: string, params?: Record<string, string | number | undefined>): Promise<T> {
  try { const response = await apiClient.get<ApiEnvelope<T>>(path, { params }); return response.data.data; } catch (error) { throw toRequestError(error); }
}

export async function postData<T, B>(path: string, body: B): Promise<T> {
  try { const response = await apiClient.post<ApiEnvelope<T>>(path, body); return response.data.data; } catch (error) { throw toRequestError(error); }
}
