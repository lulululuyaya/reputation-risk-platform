/** Types are manually derived from docs/api/openapi.yaml, the sole API contract. */
export type RiskLevelCode = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type EventStatusCode = 'NEW' | 'ANALYZED' | 'REVIEW' | 'ROUTED' | 'PROCESSING' | 'OBSERVING' | 'CLOSED' | 'REOPENED';
export type WorkOrderStatusCode = 'DRAFT' | 'ASSIGNED' | 'ACCEPTED' | 'IN_PROGRESS' | 'COMPLETED' | 'REJECTED' | 'REROUTED' | 'CANCELLED';
export const workOrderStatusCodes = ['DRAFT', 'ASSIGNED', 'ACCEPTED', 'IN_PROGRESS', 'COMPLETED', 'REJECTED', 'REROUTED', 'CANCELLED'] as const satisfies readonly WorkOrderStatusCode[];
export type SlaStatusCode = 'ON_TIME' | 'DUE_SOON' | 'OVERDUE' | 'ESCALATED';
export type RoleCode = 'OPINION_ANALYST' | 'RISK_REVIEWER' | 'CONSUMER_PROTECTION' | 'BRAND_PR' | 'BUSINESS_HANDLER' | 'LEGAL_COMPLIANCE' | 'MANAGER' | 'SYSTEM_ADMIN' | 'TECHNICAL_READONLY';
export type DataScopeCode = 'GLOBAL' | 'DEPARTMENT_RELATED' | 'OWN_DEPARTMENT' | 'READ_ONLY';
export type DisabledReasonCode = 'MISSING_PERMISSION' | 'INVALID_RESOURCE_STATE' | 'MISSING_REVIEW' | 'MISSING_ROUTING' | 'OPEN_WORK_ORDERS' | 'VERSION_STALE' | 'OUT_OF_SCOPE';
export type ErrorCode = 'VALIDATION_ERROR' | 'AUTHENTICATION_REQUIRED' | 'ACCESS_DENIED' | 'RESOURCE_NOT_FOUND' | 'STATE_TRANSITION_NOT_ALLOWED' | 'VERSION_CONFLICT' | 'IDEMPOTENCY_CONFLICT' | 'RATE_LIMITED' | 'DEPENDENCY_UNAVAILABLE' | 'INTERNAL_ERROR';
export type ActionCode =
  | 'VIEW_DETAIL' | 'START_ANALYSIS' | 'SUBMIT_REVIEW' | 'CONFIRM_ROUTING' | 'CREATE_WORK_ORDER'
  | 'START_REASSESSMENT' | 'CREATE_SECONDARY_ALERT' | 'CLOSE_EVENT'
  | 'ACCEPT_WORK_ORDER' | 'START_WORK_ORDER' | 'SUBMIT_WORK_ORDER_FEEDBACK'
  | 'REJECT_WORK_ORDER' | 'REQUEST_WORK_ORDER_REROUTING' | 'APPROVE_WORK_ORDER_REROUTING'
  | 'CANCEL_WORK_ORDER' | 'ACKNOWLEDGE_SECONDARY_ALERT' | 'RESOLVE_SECONDARY_ALERT'
  | 'CREATE_RULE_SET' | 'PUBLISH_RULE_SET' | 'MANAGE_USER_ROLES' | 'SPLIT_EVENT' | 'MERGE_EVENT';
export type EventAdjustmentActionCode = 'SPLIT_EVENT' | 'MERGE_EVENT';

export interface ApiEnvelope<T> { code: 'SUCCESS'; message: string; traceId: string; timestamp: string; data: T; }
export interface ErrorEnvelope { code: ErrorCode; message: string; traceId: string; timestamp: string; details?: Array<{ field: string; reasonCode: string; message?: string }>; }
export interface Page<T> { items: T[]; page: { pageNo: number; pageSize: number; totalCount: number; totalPages: number }; }
export interface AllowedAction { code: ActionCode; enabled: boolean; disabledReasonCode?: DisabledReasonCode | null; requiredInput: string[]; }
export interface Department { code: string; name: string; }
export type EventPlatformCode = 'WEIBO' | 'XIAOHONGSHU' | 'DOUYIN' | 'KUAISHOU' | 'BAIDU_TIEBA' | 'ZHIHU' | 'DAXIANG_NEWS' | 'HEIMAO' | 'NATION_12315' | 'FINANCE_OBSERVER';
export type EventQuerySortField = 'lastPublishedAt' | 'firstPublishedAt' | 'updatedAt' | 'currentRiskLevel' | 'potentialRiskLevel' | 'contentCount';
export type EventContentSortField = 'publishedAt' | 'currentRiskLevel' | 'potentialRiskLevel';
export type SortDirection = 'ASC' | 'DESC';
/** Event-management disposition: POSITIVE means non-negative / not a risk-disposal event. */
export type EventSentimentCode = 'NEGATIVE' | 'POSITIVE';
export type EventSentimentScope = 'NEGATIVE' | 'POSITIVE' | 'ALL';

export interface EventQuerySummary {
  eventId: string; eventCode: string; title: string; summary: string; status: EventStatusCode;
  businessCategoryCode: string; businessCategoryName: string | null; issueCode: string | null;
  currentRiskLevel: RiskLevelCode; potentialRiskLevel: RiskLevelCode; riskAssessmentSource: 'FORMAL_M4' | 'AGGREGATION_SUMMARY'; eventSentiment: EventSentimentCode; priorityLevel: RiskLevelCode;
  contentCount: number; platforms: EventPlatformCode[]; firstPublishedAt: string; lastPublishedAt: string;
  representativeContentId: string; primaryDepartment: Department | null; updatedAt: string; version: number;
}
export interface EventMemberContentStats {
  totalCount: number; primaryContentCount: number; platformCount: number;
  allRelatedContentCount: number; allRelatedPlatformCount: number; allRelatedPublisherCount: number;
}
export interface EventRepresentativeContent { contentId: string; title: string | null; textSummary: string; platformCode: EventPlatformCode; publishedAt: string; }
export interface EventMachineAnalysisSummary {
  analysisKey: 'llm-analysis-v1'; successfulContentCount: number; currentRiskLevel: RiskLevelCode;
  potentialRiskLevel: RiskLevelCode; confidence: number | null;
}
export interface EventQueryDetail extends EventQuerySummary {
  fullSummary: string; representativeContent: EventRepresentativeContent; memberContentStats: EventMemberContentStats;
  machineAnalysisSummary: EventMachineAnalysisSummary; aggregationRuleVersion: 'rule-event-cluster-v1'; humanReview: null; createdAt: string;
  isActive?: boolean; mergedIntoEventCode?: string | null; allowedActions?: AllowedAction[];
  adjustmentRecords?: EventAdjustmentRecord[];
}
export interface EventAdjustmentRecord { adjustmentRecordCode: string; operationType: 'SPLIT' | 'MERGE'; sourceEventCodes: string[]; targetEventCode: string; newEventCodes: string[]; movedContentCount: number; reason: string; operatorUserId: string; operatorRole: string; operatedAt: string; }
export interface EventAdjustmentPreview { allowed: boolean; prohibitedReasons: string[]; contentCounts: Record<string, number>; expectedContentCount: number; duplicateContentCount: number; businessCategoryConflicts: string[]; issueCodeConflicts: string[]; riskConflicts: string[]; estimatedBusinessCategoryCode: string | null; estimatedIssueCode: string | null; estimatedCurrentRiskLevel: RiskLevelCode | null; estimatedPotentialRiskLevel: RiskLevelCode | null; impactHints: string[]; }
export interface EventAdjustmentResult { adjustmentRecordCode: string; operationType: 'SPLIT' | 'MERGE'; targetEventCode: string; newEventCodes: string[]; sourceEventCodes: string[]; idempotentReplay: boolean; }
export interface EventContentPublisher { name: string | null; type: string | null; verified: boolean | null; followerCount: number | null; }
export interface EventContentAnalysisSummary {
  analysisKey: 'llm-analysis-v1'; analysisStatus: 'SUCCESS'; relevanceCode: string; sentimentCode: 'POSITIVE' | 'NEUTRAL' | 'NEGATIVE' | 'MIXED' | 'UNKNOWN';
  businessCategoryCode: string | null; issueCode: string | null; currentRiskLevel: RiskLevelCode; potentialRiskLevel: RiskLevelCode; confidence: number | null;
}
export interface EventContent {
  contentId: string; title: string | null; textSummary: string; platformCode: EventPlatformCode; platformNatureCode: string;
  publisher: EventContentPublisher; publishedAt: string; likeCount: number | null; favoriteCount: number | null;
  commentCount: number | null; repostCount: number | null; latestAnalysis: EventContentAnalysisSummary | null;
  currentRiskLevel: RiskLevelCode | null; potentialRiskLevel: RiskLevelCode | null; issueCode: string | null; issueName?: string | null;
  businessCategoryCode: string | null; businessCategoryName?: string | null; relationType: 'PRIMARY_CONTENT'; aggregationScore: number | null;
  aggregationReasons: string[]; representative: boolean;
}
export type EventQueryPage = Page<EventQuerySummary>;
export type EventContentPage = Page<EventContent>;
export type EventQueryPageEnvelope = ApiEnvelope<EventQueryPage>;
export type EventQueryDetailEnvelope = ApiEnvelope<EventQueryDetail>;
export type EventContentPageEnvelope = ApiEnvelope<EventContentPage>;
export interface WorkOrder {
  workOrderId: string; eventId: string; title: string; assigneeDepartment: Department;
  statusCode: WorkOrderStatusCode; dueAt: string | null; slaStatusCode: SlaStatusCode; version: number;
  rejection: { reasonCode: string; reason: string; rejectedAt: string } | null;
  rerouting: { requestId: string; statusCode: string; requestedAt: string } | null;
  createdAt: string; allowedActions: AllowedAction[];
}
export interface DashboardOverview {
  asOfAt: string; currentRiskCounts: Record<RiskLevelCode, number>; potentialRiskCounts: Record<RiskLevelCode, number>;
  eventStatusCounts: Array<{ code: EventStatusCode; count: number }>;
  workOrderStatusCounts: Array<{ code: WorkOrderStatusCode; count: number }>;
  openSecondaryAlertCount: number; allowedActions: AllowedAction[];
}
export interface WorkOrderFeedbackRequest { expectedVersion: number; verificationResult: string; handlingMeasures: string; completedAt: string; }
export interface WorkOrderRejectionRequest { expectedVersion: number; reasonCode: 'WRONG_DEPARTMENT' | 'DUPLICATE' | 'INSUFFICIENT_INFORMATION' | 'OUT_OF_SCOPE' | 'OTHER'; reason: string; }
export interface WorkOrderReroutingRequest { expectedVersion: number; proposedDepartmentCode?: string | null; reason: string; }
export interface WorkOrderReroutingDecision { request: { requestId: string; statusCode: string; requestedAt: string }; sourceWorkOrder: WorkOrder; successorWorkOrder: WorkOrder | null; allowedActions: AllowedAction[]; }
export interface Role { roleCode: RoleCode; name: string; permissionCodes: string[]; }
export interface User { userId: string; loginName: string; displayName: string; department: Department | null; enabled: boolean; roles: Role[]; allowedActions: AllowedAction[]; }
export interface DataScope { scopeCode: DataScopeCode; departmentCodes: string[]; }
export interface CurrentUser extends User { dataScope: DataScope; }
