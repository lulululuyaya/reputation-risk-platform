import { getData, postData } from './client';
import type { RiskLevelCode, WorkOrderStatusCode } from './contract';

export interface DemoDepartment { code: string; name: string; }
export interface DemoRisk { source: 'EVENT_RISK_ASSESSMENT' | 'PROVISIONAL_EVENT_SUMMARY'; label: string; currentRiskLevel: RiskLevelCode; potentialRiskLevel: RiskLevelCode; confidence: number | null; assessmentKey?: string; ruleVersion?: string; }
export interface DemoReview { reviewId: string; modelCurrentRiskLevel: RiskLevelCode | null; modelPotentialRiskLevel: RiskLevelCode | null; manualCurrentRiskLevel: RiskLevelCode | null; manualPotentialRiskLevel: RiskLevelCode | null; reviewDecision: 'CONFIRMED' | 'MODIFIED' | 'RETURNED'; reviewComment: string | null; reviewer: string; reviewedAt: string; }
export interface DemoRouting { routingId: string | null; issueCode: string | null; recommendedPrimaryDepartmentCode?: string | null; recommendedPrimaryDepartment: DemoDepartment | null; recommendedAssistDepartments: DemoDepartment[]; recommendedAssistDepartmentCodes?: string[]; finalPrimaryDepartment?: DemoDepartment | null; finalAssistDepartments?: DemoDepartment[]; routeReasons: Array<{ code: string; detail: string }>; manualReviewRequired: boolean; manualConfirmed: boolean; routingRuleVersion: string; operator?: string; createdAt?: string; }
export type WorkOrderCancellationReasonCode = 'DUPLICATE' | 'CREATED_BY_MISTAKE' | 'EVENT_MERGED' | 'FALSE_POSITIVE' | 'ROUTING_ERROR';
export interface DemoWorkOrder { workOrderId: string; title: string; primaryDepartment: string; status: WorkOrderStatusCode; priority: RiskLevelCode; assignee: string | null; handlingRequirement: string | null; createdAt: string; acceptedAt: string | null; completedAt: string | null; updatedAt: string; }
export interface TimelineItem { public_id: string; operation_type: string; operation_summary: string; operator: string; related_public_id: string | null; created_at: string; }
export interface DemoWorkflow { eventId: string; workflowStatus: string; risk: DemoRisk; latestReview: DemoReview | null; latestRouting: DemoRouting | null; workOrders: DemoWorkOrder[]; demoDefault: { issueCode: string; defaultWorkOrderTitle: string; defaultHandlingRequirement: string } | null; }

export const demoWorkflowApi = {
  overview: (eventId: string) => getData<DemoWorkflow>(`/events/${eventId}/workflow`),
  review: (eventId: string, body: object) => postData<DemoReview, object>(`/events/${eventId}/reviews`, body),
  recommend: (eventId: string, body: object = {}) => postData<DemoRouting, object>(`/events/${eventId}/routing/recommend`, body),
  confirm: (eventId: string, body: object) => postData<DemoRouting, object>(`/events/${eventId}/routing/confirm`, body),
  createWorkOrder: (eventId: string, body: object = {}) => postData<DemoWorkOrder, object>(`/events/${eventId}/work-orders`, body),
  reassign: (id: string, body: { primaryDepartmentCode: string; assignedUserId?: string; handlingRequirement?: string; idempotencyKey?: string }) => postData<DemoWorkOrder, typeof body>(`/work-orders/${id}/reassign`, body),
  accept: (id: string) => postData<DemoWorkOrder, object>(`/work-orders/${id}/accept`, {}),
  start: (id: string) => postData<DemoWorkOrder, object>(`/work-orders/${id}/start`, {}),
  feedback: (id: string, body: object) => postData<DemoWorkOrder, object>(`/work-orders/${id}/feedback`, body),
  complete: (id: string) => postData<DemoWorkOrder, object>(`/work-orders/${id}/complete`, {}),
  requestCancellation: (id: string, body: object) => postData<DemoWorkOrder, object>(`/work-orders/${id}/cancellation-requests`, body),
  confirmCancellation: (id: string, cancellationId: string, body: object = {}) => postData<DemoWorkOrder, object>(`/work-orders/${id}/cancellations/${cancellationId}/confirm`, body),
  rejectCancellation: (id: string, cancellationId: string, body: object = {}) => postData<DemoWorkOrder, object>(`/work-orders/${id}/cancellations/${cancellationId}/reject`, body),
  observe: (eventId: string, body: object) => postData<DemoWorkflow, object>(`/events/${eventId}/observe`, body),
  close: (eventId: string, body: object) => postData<DemoWorkflow, object>(`/events/${eventId}/close`, body),
  reopen: (eventId: string, body: object) => postData<DemoWorkflow, object>(`/events/${eventId}/reopen`, body),
  timeline: (eventId: string) => getData<TimelineItem[]>(`/events/${eventId}/timeline`),
};
