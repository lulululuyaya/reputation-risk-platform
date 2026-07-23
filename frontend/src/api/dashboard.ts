import { getData } from './client';
import type { DashboardOverview } from './contract';

export const dashboardApi = { getOverview: () => getData<DashboardOverview>('/dashboard/overview') };
