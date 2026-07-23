import type { AllowedAction, DashboardOverview, DisabledReasonCode, EventContent, EventQueryDetail, WorkOrder } from '../api/contract';

const timestamp = '2026-07-21T10:16:00.000+08:00';
const action = (code: AllowedAction['code'], enabled = true, disabledReasonCode?: DisabledReasonCode): AllowedAction => ({ code, enabled, disabledReasonCode, requiredInput: [] });

export const eventDetails: EventQueryDetail[] = [
  {
    eventId: 'EVT-0215NY607ZWV5', eventCode: 'EVT-0215NY607ZWV5', title: '信用报告异议与信息准确性讨论', summary: '征信信息争议在多个平台出现持续讨论。', status: 'ANALYZED',
    businessCategoryCode: 'CREDIT_REPORT', businessCategoryName: '征信服务', issueCode: 'CREDIT_REPORT_DISPUTE', currentRiskLevel: 'MEDIUM', potentialRiskLevel: 'HIGH', riskAssessmentSource: 'AGGREGATION_SUMMARY', eventSentiment: 'NEGATIVE', priorityLevel: 'HIGH',
    contentCount: 2, platforms: ['FINANCE_OBSERVER', 'NATION_12315'], firstPublishedAt: '2026-07-21T08:00:00.000+08:00', lastPublishedAt: '2026-07-21T10:00:00.000+08:00',
    representativeContentId: 'OPN-FINANCE_OBSERVER-0215NY603ZW5M', primaryDepartment: null, updatedAt: timestamp, version: 1,
    fullSummary: '两条已完成 llm-analysis-v1 SUCCESS 研判的征信争议内容被 M3-A 规则聚合为同一事件，待后续路由。',
    representativeContent: { contentId: 'OPN-FINANCE_OBSERVER-0215NY603ZW5M', title: '征信记录与实际情况不一致怎么办', textSummary: '用户描述征信记录与实际情况不一致，并询问核验与申诉路径。', platformCode: 'FINANCE_OBSERVER', publishedAt: '2026-07-21T08:00:00.000+08:00' },
    memberContentStats: { totalCount: 2, primaryContentCount: 2, platformCount: 2, allRelatedContentCount: 4, allRelatedPlatformCount: 3, allRelatedPublisherCount: 3 },
    machineAnalysisSummary: { analysisKey: 'llm-analysis-v1', successfulContentCount: 2, currentRiskLevel: 'MEDIUM', potentialRiskLevel: 'HIGH', confidence: 0.82 },
    aggregationRuleVersion: 'rule-event-cluster-v1', humanReview: null, createdAt: '2026-07-21T10:05:00.000+08:00',
  },
  {
    eventId: 'EVT-0215NY607ZWV6', eventCode: 'EVT-0215NY607ZWV6', title: '信用卡权益调整咨询', summary: '权益调整后出现集中咨询，暂无 issueCode。', status: 'OBSERVING',
    businessCategoryCode: 'CARD_BENEFITS', businessCategoryName: '信用卡权益', issueCode: null, currentRiskLevel: 'LOW', potentialRiskLevel: 'MEDIUM', riskAssessmentSource: 'AGGREGATION_SUMMARY', eventSentiment: 'POSITIVE', priorityLevel: 'MEDIUM',
    contentCount: 1, platforms: ['XIAOHONGSHU'], firstPublishedAt: '2026-07-21T09:10:00.000+08:00', lastPublishedAt: '2026-07-21T09:10:00.000+08:00',
    representativeContentId: 'OPN-XIAOHONGSHU-0215NY603ZW5N', primaryDepartment: { code: 'OU-CONSUMER-PROTECTION', name: '消费者权益保护部' }, updatedAt: timestamp, version: 0,
    fullSummary: '用户对权益调整后的适用规则进行咨询。当前保留为低风险观察事件。',
    representativeContent: { contentId: 'OPN-XIAOHONGSHU-0215NY603ZW5N', title: '新权益规则怎么理解', textSummary: '用户询问权益调整的具体适用范围。', platformCode: 'XIAOHONGSHU', publishedAt: '2026-07-21T09:10:00.000+08:00' },
    memberContentStats: { totalCount: 1, primaryContentCount: 1, platformCount: 1, allRelatedContentCount: 2, allRelatedPlatformCount: 1, allRelatedPublisherCount: 2 },
    machineAnalysisSummary: { analysisKey: 'llm-analysis-v1', successfulContentCount: 0, currentRiskLevel: 'LOW', potentialRiskLevel: 'MEDIUM', confidence: null },
    aggregationRuleVersion: 'rule-event-cluster-v1', humanReview: null, createdAt: '2026-07-21T09:20:00.000+08:00',
  },
];

export const eventContents: Record<string, EventContent[]> = {
  'EVT-0215NY607ZWV5': [
    {
      contentId: 'OPN-FINANCE_OBSERVER-0215NY603ZW5M', title: '征信记录与实际情况不一致怎么办', textSummary: '用户描述征信记录与实际情况不一致，并询问核验与申诉路径。', platformCode: 'FINANCE_OBSERVER', platformNatureCode: 'NEWS',
      publisher: { name: '财经观察员', type: 'MEDIA', verified: true, followerCount: 120000 }, publishedAt: '2026-07-21T08:00:00.000+08:00', likeCount: 118, favoriteCount: 22, commentCount: 36, repostCount: 9,
      latestAnalysis: { analysisKey: 'llm-analysis-v1', analysisStatus: 'SUCCESS', relevanceCode: 'RELEVANT', sentimentCode: 'NEGATIVE', businessCategoryCode: 'CREDIT_REPORT', issueCode: 'CREDIT_REPORT_DISPUTE', currentRiskLevel: 'MEDIUM', potentialRiskLevel: 'HIGH', confidence: 0.82 },
      currentRiskLevel: 'MEDIUM', potentialRiskLevel: 'HIGH', issueCode: 'CREDIT_REPORT_DISPUTE', businessCategoryCode: 'CREDIT_REPORT', relationType: 'PRIMARY_CONTENT', aggregationScore: 0.94, aggregationReasons: ['ISSUE_CODE_MATCH', 'WITHIN_TIME_WINDOW'], representative: true,
    },
    {
      contentId: 'OPN-NATION_12315-0215NY603ZW5P', title: '征信异议处理经验分享', textSummary: '发布者分享征信异议处理步骤，评论区出现相似的准确性争议描述。', platformCode: 'NATION_12315', platformNatureCode: 'GOVERNMENT_SERVICE',
      publisher: { name: null, type: null, verified: null, followerCount: null }, publishedAt: '2026-07-21T10:00:00.000+08:00', likeCount: null, favoriteCount: null, commentCount: 18, repostCount: null,
      latestAnalysis: { analysisKey: 'llm-analysis-v1', analysisStatus: 'SUCCESS', relevanceCode: 'RELEVANT', sentimentCode: 'NEGATIVE', businessCategoryCode: 'CREDIT_REPORT', issueCode: 'CREDIT_REPORT_DISPUTE', currentRiskLevel: 'MEDIUM', potentialRiskLevel: 'HIGH', confidence: 0.76 },
      currentRiskLevel: 'MEDIUM', potentialRiskLevel: 'HIGH', issueCode: 'CREDIT_REPORT_DISPUTE', businessCategoryCode: 'CREDIT_REPORT', relationType: 'PRIMARY_CONTENT', aggregationScore: 0.89, aggregationReasons: ['ISSUE_CODE_MATCH', 'WITHIN_TIME_WINDOW'], representative: false,
    },
  ],
  'EVT-0215NY607ZWV6': [
    {
      contentId: 'OPN-XIAOHONGSHU-0215NY603ZW5N', title: '新权益规则怎么理解', textSummary: '用户询问权益调整的具体适用范围。', platformCode: 'XIAOHONGSHU', platformNatureCode: 'SOCIAL',
      publisher: { name: '普通用户', type: 'USER', verified: false, followerCount: null }, publishedAt: '2026-07-21T09:10:00.000+08:00', likeCount: 5, favoriteCount: null, commentCount: 3, repostCount: null,
      latestAnalysis: null, currentRiskLevel: null, potentialRiskLevel: null, issueCode: null, businessCategoryCode: null,
      relationType: 'PRIMARY_CONTENT', aggregationScore: 0.85, aggregationReasons: ['BUSINESS_CATEGORY_MATCH'], representative: true,
    },
  ],
};

export const workOrders: WorkOrder[] = [
  { workOrderId: 'WO-20260720-001', eventId: 'EVT-0215NY607ZWV5', title: '核验征信异议处理记录', assigneeDepartment: { code: 'OU-CONSUMER-PROTECTION', name: '消费者权益保护部' }, statusCode: 'ASSIGNED', dueAt: '2026-07-21T12:00:00.000+08:00', slaStatusCode: 'DUE_SOON', version: 3, rejection: null, rerouting: null, createdAt: '2026-07-20T10:05:00.000+08:00', allowedActions: [action('VIEW_DETAIL'), action('ACCEPT_WORK_ORDER'), action('REJECT_WORK_ORDER'), action('START_WORK_ORDER', false, 'INVALID_RESOURCE_STATE'), action('SUBMIT_WORK_ORDER_FEEDBACK', false, 'INVALID_RESOURCE_STATE'), action('REQUEST_WORK_ORDER_REROUTING', false, 'INVALID_RESOURCE_STATE')] },
  { workOrderId: 'WO-20260720-002', eventId: 'EVT-0215NY607ZWV6', title: '跟进权益咨询反馈', assigneeDepartment: { code: 'OU-CONSUMER-PROTECTION', name: '消费者权益保护部' }, statusCode: 'IN_PROGRESS', dueAt: '2026-07-21T09:00:00.000+08:00', slaStatusCode: 'ESCALATED', version: 5, rejection: null, rerouting: null, createdAt: '2026-07-20T10:05:00.000+08:00', allowedActions: [action('VIEW_DETAIL'), action('ACCEPT_WORK_ORDER', false, 'INVALID_RESOURCE_STATE'), action('START_WORK_ORDER', false, 'INVALID_RESOURCE_STATE'), action('SUBMIT_WORK_ORDER_FEEDBACK'), action('REJECT_WORK_ORDER', false, 'INVALID_RESOURCE_STATE'), action('REQUEST_WORK_ORDER_REROUTING')] },
];

export function dashboardOverview(): DashboardOverview {
  return {
    asOfAt: timestamp, currentRiskCounts: { LOW: 1, MEDIUM: 1, HIGH: 0, CRITICAL: 0 }, potentialRiskCounts: { LOW: 0, MEDIUM: 1, HIGH: 1, CRITICAL: 0 },
    eventStatusCounts: [{ code: 'ANALYZED', count: 1 }, { code: 'OBSERVING', count: 1 }], workOrderStatusCounts: [{ code: 'ASSIGNED', count: 1 }, { code: 'IN_PROGRESS', count: 1 }], openSecondaryAlertCount: 0, allowedActions: [action('VIEW_DETAIL')],
  };
}

export function setWorkOrderActions(workOrder: WorkOrder): void {
  const fixed = [action('VIEW_DETAIL')];
  if (workOrder.rerouting?.statusCode === 'PENDING') { workOrder.allowedActions = fixed; return; }
  if (workOrder.statusCode === 'ASSIGNED') workOrder.allowedActions = [...fixed, action('ACCEPT_WORK_ORDER'), action('REJECT_WORK_ORDER')];
  else if (workOrder.statusCode === 'ACCEPTED') workOrder.allowedActions = [...fixed, action('START_WORK_ORDER'), action('REQUEST_WORK_ORDER_REROUTING')];
  else if (workOrder.statusCode === 'IN_PROGRESS') workOrder.allowedActions = [...fixed, action('SUBMIT_WORK_ORDER_FEEDBACK'), action('REQUEST_WORK_ORDER_REROUTING')];
  else workOrder.allowedActions = fixed;
}
