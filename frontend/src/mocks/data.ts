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
  {
    eventId: 'EVT-0215NY607ZWV7', eventCode: 'EVT-0215NY607ZWV7', title: '账单金额说明争议', summary: '用于人工事件纠正演示的低风险早期事件。', status: 'REVIEW',
    businessCategoryCode: 'BILLING', businessCategoryName: '账单服务', issueCode: 'INTEREST_FEE', currentRiskLevel: 'LOW', potentialRiskLevel: 'MEDIUM', riskAssessmentSource: 'AGGREGATION_SUMMARY', eventSentiment: 'NEGATIVE', priorityLevel: 'MEDIUM',
    contentCount: 2, platforms: ['WEIBO', 'ZHIHU'], firstPublishedAt: '2026-07-21T08:20:00.000+08:00', lastPublishedAt: '2026-07-21T09:30:00.000+08:00', representativeContentId: 'OPN-WEIBO-0215NY603ZW5Q', primaryDepartment: null, updatedAt: timestamp, version: 1,
    fullSummary: '该演示事件未确认路由、未创建工单、未生成知识候选，可由舆情分析人员执行拆分或合并。', representativeContent: { contentId: 'OPN-WEIBO-0215NY603ZW5Q', title: '账单金额与说明不一致', textSummary: '用户认为账单金额与页面说明存在差异。', platformCode: 'WEIBO', publishedAt: '2026-07-21T08:20:00.000+08:00' }, memberContentStats: { totalCount: 2, primaryContentCount: 2, platformCount: 2, allRelatedContentCount: 2, allRelatedPlatformCount: 2, allRelatedPublisherCount: 2 }, machineAnalysisSummary: { analysisKey: 'llm-analysis-v1', successfulContentCount: 2, currentRiskLevel: 'LOW', potentialRiskLevel: 'MEDIUM', confidence: 0.71 }, aggregationRuleVersion: 'rule-event-cluster-v1', humanReview: null, createdAt: '2026-07-21T09:35:00.000+08:00', adjustmentRecords: [],
  },
  {
    eventId: 'EVT-0215NY607ZWV8', eventCode: 'EVT-0215NY607ZWV8', title: '账单规则咨询重复事件', summary: '用于合并演示的重复早期事件。', status: 'ANALYZED',
    businessCategoryCode: 'BILLING', businessCategoryName: '账单服务', issueCode: 'INTEREST_FEE', currentRiskLevel: 'LOW', potentialRiskLevel: 'LOW', riskAssessmentSource: 'AGGREGATION_SUMMARY', eventSentiment: 'NEGATIVE', priorityLevel: 'LOW',
    contentCount: 1, platforms: ['WEIBO'], firstPublishedAt: '2026-07-21T09:50:00.000+08:00', lastPublishedAt: '2026-07-21T09:50:00.000+08:00', representativeContentId: 'OPN-WEIBO-0215NY603ZW5S', primaryDepartment: null, updatedAt: timestamp, version: 1,
    fullSummary: '该演示事件可与账单金额说明争议事件合并。', representativeContent: { contentId: 'OPN-WEIBO-0215NY603ZW5S', title: '账单规则看不明白', textSummary: '用户询问账单金额和规则说明。', platformCode: 'WEIBO', publishedAt: '2026-07-21T09:50:00.000+08:00' }, memberContentStats: { totalCount: 1, primaryContentCount: 1, platformCount: 1, allRelatedContentCount: 1, allRelatedPlatformCount: 1, allRelatedPublisherCount: 1 }, machineAnalysisSummary: { analysisKey: 'llm-analysis-v1', successfulContentCount: 1, currentRiskLevel: 'LOW', potentialRiskLevel: 'LOW', confidence: 0.68 }, aggregationRuleVersion: 'rule-event-cluster-v1', humanReview: null, createdAt: '2026-07-21T09:55:00.000+08:00', adjustmentRecords: [],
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
  'EVT-0215NY607ZWV7': [
    { contentId: 'OPN-WEIBO-0215NY603ZW5Q', title: '账单金额与说明不一致', textSummary: '用户认为账单金额与页面说明存在差异。', platformCode: 'WEIBO', platformNatureCode: 'SOCIAL', publisher: { name: '模拟用户甲', type: 'USER', verified: false, followerCount: 80 }, publishedAt: '2026-07-21T08:20:00.000+08:00', likeCount: 6, favoriteCount: 1, commentCount: 3, repostCount: 1, latestAnalysis: { analysisKey: 'llm-analysis-v1', analysisStatus: 'SUCCESS', relevanceCode: 'RELEVANT', sentimentCode: 'NEGATIVE', businessCategoryCode: 'BILLING', issueCode: 'INTEREST_FEE', currentRiskLevel: 'LOW', potentialRiskLevel: 'MEDIUM', confidence: 0.71 }, currentRiskLevel: 'LOW', potentialRiskLevel: 'MEDIUM', issueCode: 'INTEREST_FEE', businessCategoryCode: 'BILLING', relationType: 'PRIMARY_CONTENT', aggregationScore: 0.86, aggregationReasons: ['DEMO_EARLY_EVENT'], representative: true },
    { contentId: 'OPN-ZHIHU-0215NY603ZW5R', title: '账单说明需要更清楚', textSummary: '用户建议改善账单规则解释。', platformCode: 'ZHIHU', platformNatureCode: 'SOCIAL', publisher: { name: '模拟用户乙', type: 'USER', verified: false, followerCount: 35 }, publishedAt: '2026-07-21T09:30:00.000+08:00', likeCount: 2, favoriteCount: 0, commentCount: 1, repostCount: 0, latestAnalysis: { analysisKey: 'llm-analysis-v1', analysisStatus: 'SUCCESS', relevanceCode: 'RELEVANT', sentimentCode: 'NEGATIVE', businessCategoryCode: 'BILLING', issueCode: 'INTEREST_FEE', currentRiskLevel: 'LOW', potentialRiskLevel: 'LOW', confidence: 0.69 }, currentRiskLevel: 'LOW', potentialRiskLevel: 'LOW', issueCode: 'INTEREST_FEE', businessCategoryCode: 'BILLING', relationType: 'PRIMARY_CONTENT', aggregationScore: 0.81, aggregationReasons: ['DEMO_EARLY_EVENT'], representative: false },
  ],
  'EVT-0215NY607ZWV8': [
    { contentId: 'OPN-WEIBO-0215NY603ZW5S', title: '账单规则看不明白', textSummary: '用户询问账单金额和规则说明。', platformCode: 'WEIBO', platformNatureCode: 'SOCIAL', publisher: { name: '模拟用户丙', type: 'USER', verified: false, followerCount: 20 }, publishedAt: '2026-07-21T09:50:00.000+08:00', likeCount: 1, favoriteCount: 0, commentCount: 0, repostCount: 0, latestAnalysis: { analysisKey: 'llm-analysis-v1', analysisStatus: 'SUCCESS', relevanceCode: 'RELEVANT', sentimentCode: 'NEGATIVE', businessCategoryCode: 'BILLING', issueCode: 'INTEREST_FEE', currentRiskLevel: 'LOW', potentialRiskLevel: 'LOW', confidence: 0.68 }, currentRiskLevel: 'LOW', potentialRiskLevel: 'LOW', issueCode: 'INTEREST_FEE', businessCategoryCode: 'BILLING', relationType: 'PRIMARY_CONTENT', aggregationScore: 0.79, aggregationReasons: ['DEMO_EARLY_EVENT'], representative: true },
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
