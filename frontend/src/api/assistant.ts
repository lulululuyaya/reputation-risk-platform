import { postData } from './client';

/** Frozen frontend projection of docs/api/ASSISTANT_CHAT_CONTRACT.md. */
export type AssistantPageType = 'DASHBOARD' | 'EVENT_LIST' | 'EVENT_DETAIL' | 'WORK_ORDER_LIST' | 'WORK_ORDER_DETAIL' | 'KNOWLEDGE_SEARCH' | 'CASE_DETAIL' | 'SOP_DETAIL' | 'OTHER';
export type AssistantAnswerMode = 'MODEL' | 'TEMPLATE_FALLBACK';
export type AssistantTool =
  | 'get_event_context' | 'get_event_timeline' | 'get_latest_risk' | 'get_latest_review'
  | 'get_latest_routing' | 'get_event_work_orders' | 'search_published_knowledge'
  | 'generate_case_candidate_draft' | 'generate_sop_candidate_draft';
export type AssistantReferenceType = 'EVENT' | 'RISK_ASSESSMENT' | 'REVIEW' | 'MANUAL_REVIEW' | 'ROUTING' | 'WORK_ORDER' | 'CASE' | 'SOP';
export type AssistantWarningCode =
  | 'TEMPLATE_FALLBACK' | 'MODEL_NOT_ENABLED' | 'MODEL_STUB_NOT_AVAILABLE' | 'RISK_NOT_AVAILABLE' | 'TIMELINE_NOT_AVAILABLE'
  | 'NO_MANUAL_REVIEW' | 'REVIEW_NOT_AVAILABLE' | 'NO_ROUTING' | 'ROUTING_NOT_AVAILABLE' | 'NO_WORK_ORDERS' | 'WORK_ORDERS_NOT_AVAILABLE'
  | 'ISSUE_CODE_MISSING' | 'RISK_FALLBACK_INCLUDED' | 'RISK_FEATURES_INSUFFICIENT' | 'PARTIAL_DATA_NOT_VISIBLE'
  | 'KNOWLEDGE_NOT_ENABLED' | 'NO_PUBLISHED_KNOWLEDGE' | 'DRAFT_ONLY';
export type AssistantSuggestedActionCode =
  | 'OPEN_EVENT_DETAIL' | 'OPEN_EVENT_REVIEW' | 'OPEN_ROUTING_DETAIL' | 'OPEN_WORK_ORDER_DETAIL' | 'OPEN_WORK_ORDER_CREATE' | 'REFRESH_ASSISTANT_CONTEXT'
  | 'VIEW_EVENT_DETAIL' | 'VIEW_LATEST_RISK' | 'VIEW_LATEST_REVIEW' | 'VIEW_LATEST_ROUTING'
  | 'VIEW_EVENT_WORK_ORDERS' | 'SEARCH_PUBLISHED_KNOWLEDGE'
  | 'PREPARE_CASE_CANDIDATE_DRAFT' | 'PREPARE_SOP_CANDIDATE_DRAFT';

export interface AssistantChatRequest {
  pageType: AssistantPageType;
  /** @deprecated Use eventPublicId or workOrderPublicId instead. Kept for backward compat. */
  resourcePublicId?: string;
  question: string;
}

/** New universal ask contract — resourcePublicId is replaced with optional event/work order IDs. */
export interface AssistantAskRequest {
  question: string;
  pageType: AssistantPageType;
  eventPublicId?: string;
  workOrderPublicId?: string;
  filters?: Record<string, string | number | boolean | string[]>;
}
export interface AssistantReference {
  referenceType: AssistantReferenceType;
  resourcePublicId: string;
  title: string;
  summary: string | null;
}
export interface AssistantWarning {
  code: AssistantWarningCode;
  level: 'INFO' | 'WARNING';
  message: string;
}
export interface AssistantSuggestedAction {
  actionCode: AssistantSuggestedActionCode;
  label: string;
  description: string | null;
  targetPageType: AssistantPageType;
  resourcePublicId: string;
  requiresHumanConfirmation: boolean;
}
export interface AssistantToolResult {
  tool: AssistantTool;
  success: boolean;
  durationMs: number;
  resourcePublicId: string;
  errorType: string | null;
  data: Record<string, unknown> | null;
}
export interface AssistantChatResponse {
  answer: string;
  answerMode: AssistantAnswerMode;
  references: AssistantReference[];
  warnings: AssistantWarning[];
  usedTools: AssistantTool[];
  toolResults: AssistantToolResult[];
  quickQuestions: string[];
  suggestedActions: AssistantSuggestedAction[];
}

export const assistantApi = {
  chat: (request: AssistantChatRequest) => postData<AssistantChatResponse, AssistantChatRequest>('/assistant/chat', request),
};
