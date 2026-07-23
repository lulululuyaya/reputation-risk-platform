import { getData } from './client';
import type { CurrentUser } from './contract';

export const identityApi = { getMe: () => getData<CurrentUser>('/me') };
