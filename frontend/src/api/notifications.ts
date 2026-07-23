import { apiClient, getData, postData } from './client';

export type NotificationFilter = 'ALL' | 'UNREAD' | 'READ';
export type NotificationType = 'WORK_ORDER_ASSIGNED' | 'WORK_ORDER_REASSIGNED';
export interface NotificationItem {
  notification_code: string; notification_type: NotificationType; severity: string; title: string; content: string;
  business_type: string; business_code: string; target_route: string; source_action: string;
  read_status: 'UNREAD' | 'READ'; read_at: string | null; created_at: string;
}
export interface NotificationPage { items: NotificationItem[]; page: { pageNo: number; pageSize: number; totalCount: number; totalPages: number } }

export const notificationsApi = {
  unreadCount: () => getData<{ unreadCount: number }>('/notifications/unread-count'),
  recent: (limit = 8) => getData<NotificationItem[]>('/notifications/recent', { limit }),
  list: (filter: NotificationFilter = 'ALL', pageNo = 1, pageSize = 20) => getData<NotificationPage>('/notifications', { filter, pageNo, pageSize }),
  read: (notificationCode: string) => patchData<{ notificationCode: string; read: boolean }>(`/notifications/${notificationCode}/read`),
  readAll: () => postData<{ readAll: boolean }, Record<string, never>>('/notifications/read-all', {}),
};

async function patchData<T>(path: string) {
  return (await apiClient.patch<{ data: T }>(path)).data.data;
}
