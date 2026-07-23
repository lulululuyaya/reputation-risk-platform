import { getData, postData } from './client';
import type { Page, WorkOrder, WorkOrderFeedbackRequest, WorkOrderRejectionRequest, WorkOrderReroutingDecision, WorkOrderReroutingRequest, WorkOrderStatusCode } from './contract';

export const workOrdersApi = {
  list: (filters: { statusCode?: WorkOrderStatusCode; assigneeDepartmentCode?: string } = {}) => getData<Page<WorkOrder>>('/work-orders', { pageNo: 1, pageSize: 50, ...filters }),
  get: (workOrderId: string) => getData<WorkOrder>(`/work-orders/${workOrderId}`),
  accept: (workOrderId: string, expectedVersion: number) => postData<WorkOrder, { expectedVersion: number }>(`/work-orders/${workOrderId}/acceptance`, { expectedVersion }),
  start: (workOrderId: string, expectedVersion: number) => postData<WorkOrder, { expectedVersion: number }>(`/work-orders/${workOrderId}/start`, { expectedVersion }),
  feedback: (workOrderId: string, request: WorkOrderFeedbackRequest) => postData<WorkOrder, WorkOrderFeedbackRequest>(`/work-orders/${workOrderId}/feedback`, request),
  reject: (workOrderId: string, request: WorkOrderRejectionRequest) => postData<WorkOrder, WorkOrderRejectionRequest>(`/work-orders/${workOrderId}/rejections`, request),
  requestRerouting: (workOrderId: string, request: WorkOrderReroutingRequest) => postData<WorkOrderReroutingDecision, WorkOrderReroutingRequest>(`/work-orders/${workOrderId}/rerouting-requests`, request)
};
