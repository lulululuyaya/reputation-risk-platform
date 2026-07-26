import type { EventContentSortField, EventPlatformCode, EventQuerySortField, EventStatusCode, RiskLevelCode, SlaStatusCode, WorkOrderStatusCode } from '../api/contract';

const riskLabels: Record<RiskLevelCode, string> = {
  LOW: '低风险',
  MEDIUM: '中风险',
  HIGH: '高风险',
  CRITICAL: '重大风险',
};

const eventStatusLabels: Record<EventStatusCode, string> = {
  NEW: '新建',
  ANALYZED: '已研判',
  REVIEW: '待人工复核',
  ROUTED: '已路由',
  PROCESSING: '处理中',
  OBSERVING: '观察中',
  CLOSED: '已关闭',
  REOPENED: '重新开启',
};

const workOrderStatusLabels: Record<WorkOrderStatusCode, string> = {
  DRAFT: '草稿',
  ASSIGNED: '待接单',
  ACCEPTED: '已接单',
  IN_PROGRESS: '处理中',
  COMPLETED: '已完成',
  REJECTED: '已驳回',
  REROUTED: '已重路由',
  CANCELLED: '已取消',
};

const slaStatusLabels: Record<SlaStatusCode, string> = {
  ON_TIME: '时效正常',
  DUE_SOON: '即将超时',
  OVERDUE: '已超时',
  ESCALATED: '已升级',
};

const eventSortFieldLabels: Record<EventQuerySortField, string> = {
  lastPublishedAt: '最近发布时间',
  firstPublishedAt: '最早发布时间',
  updatedAt: '最近更新时间',
  currentRiskLevel: '当前风险等级',
  potentialRiskLevel: '潜在风险等级',
  contentCount: '关联舆情数量',
};

const eventContentSortFieldLabels: Record<EventContentSortField, string> = {
  publishedAt: '发布时间',
  currentRiskLevel: '当前风险等级',
  potentialRiskLevel: '潜在风险等级',
};

const platformLabels: Record<EventPlatformCode, string> = {
  WEIBO: '微博',
  XIAOHONGSHU: '小红书',
  DOUYIN: '抖音',
  KUAISHOU: '快手',
  BAIDU_TIEBA: '百度贴吧',
  ZHIHU: '知乎',
  DAXIANG_NEWS: '大象新闻',
  HEIMAO: '黑猫投诉',
  NATION_12315: '全国 12315 平台',
  FINANCE_OBSERVER: '财经观察网',
};

const businessCategoryLabels: Record<string, string> = {
  UNCLASSIFIED: '待人工确认',
  COLLECTION: '催收管理',
  REPAYMENT: '还款服务',
  BENEFITS: '客户权益',
  DIGITAL_CHANNEL: '数字渠道',
  FEE: '费用与息费',
  MARKETING: '营销宣传',
  ACCOUNT: '账户与安全',
  COLLECTION_METHOD: '催收方式',
  REPAYMENT_METHOD: '还款方式',
  INTEREST_FEE: '息费收取',
  CARD_ISSUANCE_REVIEW: '发卡审核',
  CREDIT_REVIEW: '信贷审核',
  CREDIT_REPORT_DISPUTE: '征信异议',
  DATA_LEAK: '信息泄露',
  QUESTIONABLE_TRANSACTION: '疑问交易',
  ACCOUNT_SECURITY: '账户安全',
  ACCOUNT_RESTRICTION: '账户限制',
  TELEMARKETING: '电话营销',
  INSURANCE_PRODUCT: '保险产品',
  CARD_MARKETING: '卡片营销',
  CARD_APPLICATION_TIME: '办卡时效',
  INSTALLMENT_CARD: '分期卡',
  CREDIT_REPORT: '征信服务',
  CARD_BENEFITS: '信用卡权益',
};

/** 已在当前数据范围与 Mock 数据中出现的部门编码；提交筛选时仍使用原编码。 */
const departmentLabels: Record<string, string> = {
  'OU-OPINION-MGMT': '舆情管理部',
  'OU-COLLECTION': '催收管理部',
  'OU-CONSUMER-PROTECTION': '消费者权益保护部',
  'OU-DIGITAL-CHANNEL': '数字渠道部',
  OPINION_PR: '舆情与公关协同组',
  TRADING_ASSET_RISK: '交易及资产风险管理部',
  CREDIT_RISK: '信用风险管理部',
  CUSTOMER_SERVICE: '客户服务部',
  OPERATIONS: '运营管理部',
  DIVERSIFIED_MARKETING: '多元营销中心',
  MARKETING_PROMOTION: '行销推广部',
  CUSTOMER_OPERATIONS: '客户经营部',
  MARKET_PLANNING: '市场企划部',
};

export const departmentOptions = Object.entries(departmentLabels)
  .filter(([code]) => !code.startsWith('OU-'))
  .map(([code, name]) => ({ code, name }));

/** 与 `issue_definition` 基础字典一致的业务事件分类；请求仍提交 code，界面仅展示 name。 */
export const issueOptions = [
  { code: 'ISSUE_01', name: '信用卡年费' },
  { code: 'ISSUE_02', name: '信用额度' },
  { code: 'ISSUE_03', name: '临时额度' },
  { code: 'ISSUE_04', name: '分期业务' },
  { code: 'ISSUE_05', name: '分期手续费' },
  { code: 'ISSUE_06', name: '最低还款' },
  { code: 'ISSUE_07', name: '逾期还款' },
  { code: 'ISSUE_08', name: '征信记录' },
  { code: 'ISSUE_09', name: '催收管理' },
  { code: 'ISSUE_10', name: '协商还款' },
  { code: 'ISSUE_11', name: '信用卡盗刷' },
  { code: 'ISSUE_12', name: '资金安全' },
  { code: 'ISSUE_13', name: '信息泄露' },
  { code: 'ISSUE_14', name: '营销误导' },
  { code: 'ISSUE_15', name: '权益缩水' },
  { code: 'ISSUE_16', name: '积分兑换' },
  { code: 'ISSUE_17', name: '机场贵宾厅' },
  { code: 'ISSUE_18', name: '商户优惠' },
  { code: 'ISSUE_19', name: '信用卡申请' },
  { code: 'ISSUE_20', name: '风控降额' },
  { code: 'ISSUE_21', name: '账户冻结' },
  { code: 'ISSUE_22', name: '注销信用卡' },
  { code: 'ISSUE_23', name: '客服体验' },
  { code: 'ISSUE_24', name: '阳光生活 APP 故障' },
  { code: 'ISSUE_25', name: '还款到账延迟' },
  { code: 'ISSUE_26', name: '正向品牌宣传' },
  { code: 'ISSUE_27', name: '冒充银行客服诈骗' },
  { code: 'ISSUE_28', name: '虚假协商还款代办' },
  { code: 'ISSUE_29', name: '监管风险提示' },
  { code: 'ISSUE_30', name: '财经行业分析' },
] as const;

const issueLabels: Record<(typeof issueOptions)[number]['code'], string> = Object.fromEntries(
  issueOptions.map((issue) => [issue.code, issue.name]),
) as Record<(typeof issueOptions)[number]['code'], string>;

/** M2 Mock 曾返回业务分类编码；仅用于展示兼容，后端正式契约仍以 issueCode 为准。 */
const legacyIssueLabels: Record<string, string> = {
  CREDIT_REPORT_DISPUTE: '征信记录争议',
};

const commonCodeLabels: Record<string, string> = {
  HIGH_VALUE_PINNED: '高价值事件固定路由',
  INSTALLMENT_PRODUCT: '分期产品',
  PENDING: '待处理',
  SUCCESS: '成功',
  FAILED: '失败',
  RUNNING: '运行中',
  GLOBAL: '全局',
  OWN_DEPARTMENT: '本部门',
  DEPARTMENT_RELATED: '本部门相关',
  AUTO: '自动选择',
  MODEL: '模型调用',
  MODEL_PREFERRED: '优先调用模型',
  FALLBACK: '安全模板调用',
  FALLBACK_ONLY: '仅使用安全模板',
  TEMPLATE_FALLBACK: '安全模板调用',
  MYSQL_FILTER_KEYWORD: '数据库关键词检索',
  RULE_BASED: '规则评分',
  CASE: '历史案例',
  SOP: '标准操作流程',
  CASE_AND_SOP: '案例与标准操作流程',
  GENERATED: '已生成',
  GENERATING: '生成中',
  CONFIRMED: '已确认模型结果',
  MODIFIED: '已人工调整',
  RETURNED: '已退回',
  REVIEW_PENDING: '待审核',
  PENDING_REVIEW: '待人工复核',
  APPROVED: '审核通过',
  PUBLISHED: '已发布',
  ARCHIVED: '已归档',
  DRAFT: '草稿',
  RELEVANT: '相关',
  IRRELEVANT: '不相关',
  POSITIVE: '正向',
  NEGATIVE: '负向',
  NEUTRAL: '中性',
  MIXED: '混合',
  UNKNOWN: '未知',
  CONCERN: '关注担忧',
  QUESTION: '质疑',
  COMPLAINT: '投诉',
  ANGER: '愤怒',
  CALM: '平稳',
  URGENT: '紧急',
  NORMAL: '常规',
  ROUTING_PENDING: '待确认部门路由',
  PINNED_DEMO_CHAIN: '重点演示闭环',
  INSUFFICIENT_DATA: '数据不足',
  RISING: '升温',
  STABLE: '平稳',
  FALLING: '回落',
  PRIMARY_CONTENT: '主舆情',
  RELATED_CONTENT: '关联舆情',
  ISSUE_CODE_MATCH: '业务问题一致',
  WITHIN_TIME_WINDOW: '发布时间接近',
  BUSINESS_CATEGORY_MATCH: '业务分类一致',
  TEXT_SIMILARITY: '文本主题相似',
  TITLE_SIMILARITY: '文本主题相似',
  SEMANTIC_SIMILARITY: '文本主题相似',
  INFO: '提示',
  WARNING: '警告',
  EVENT: '事件',
  RISK_ASSESSMENT: '风险评估',
  MANUAL_REVIEW: '人工复核',
  ROUTING: '部门路由',
  WORK_ORDER: '工单',
  FALLBACK_TEMPLATE: '安全模板调用',
  RULE_ONLY: '仅规则处理',
  TEMPLATE_RESULT: '模板结果',
  AI_RESULT: 'AI 辅助结果',
  READ: '已读',
  UNREAD: '未读',
  WORK_ORDER_ASSIGNED: '首次派发',
  WORK_ORDER_REASSIGNED: '重新派发',
};

const agentOutputFieldLabels: Record<string, string> = {
  overallSentiment: '整体情绪',
  stance: '立场倾向',
  dominantEmotion: '主要情绪',
  emotionIntensity: '情绪强度',
  isEscalating: '是否存在升级趋势',
  coreAppeal: '核心诉求',
  businessCategoryCode: '业务分类',
  issueCode: '事件分类',
  affectedScope: '影响范围',
  semanticCurrentRiskLevel: '语义当前风险',
  semanticPotentialRiskLevel: '语义潜在风险',
  manualReviewRequired: '是否需要人工复核',
};

export const riskLabel = (code: RiskLevelCode) => riskLabels[code];
export const eventStatusLabel = (code: EventStatusCode) => eventStatusLabels[code];
export const workOrderStatusLabel = (code: WorkOrderStatusCode) => workOrderStatusLabels[code];
export const slaStatusLabel = (code: SlaStatusCode) => slaStatusLabels[code];
export const eventSortFieldLabel = (code: EventQuerySortField) => eventSortFieldLabels[code];
export const eventContentSortFieldLabel = (code: EventContentSortField) => eventContentSortFieldLabels[code];
export const platformLabel = (code: EventPlatformCode | string) => platformLabels[code as EventPlatformCode] ?? code;
export const businessCategoryLabel = (code: string) => businessCategoryLabels[code] ?? code;
export const businessCategoryDisplayLabel = (code: string | null | undefined) => code ? businessCategoryLabel(code) : '待人工确认';
export const departmentLabel = (code: string) => departmentLabels[code] ?? code;
export const issueLabel = (code: string) => issueLabels[code as keyof typeof issueLabels] ?? legacyIssueLabels[code] ?? '待确认分类';
export const issueDisplayLabel = (code: string | null | undefined) => code ? issueLabel(code) : '待人工确认';
export const commonCodeLabel = (code: string | null | undefined) => code ? commonCodeLabels[code] ?? code : '暂无';
export const agentOutputFieldLabel = (field: string) => agentOutputFieldLabels[field] ?? field;
export const yesNoLabel = (value: unknown) => value === true || value === 'true' ? '是' : value === false || value === 'false' ? '否' : String(value ?? '暂无');
export const dataScopeLabel = (code: string | null | undefined) => commonCodeLabel(code);
export const notificationTypeLabel = (code: string | null | undefined) => commonCodeLabel(code);
export const notificationReadStatusLabel = (code: string | null | undefined) => commonCodeLabel(code);
export const assistantAnswerModeLabel = (code: string | null | undefined) => code === 'TEMPLATE_FALLBACK' ? '规则辅助结果' : code === 'MODEL' ? 'AI 辅助结果' : commonCodeLabel(code);

export function codeLabel(code: string) {
  return riskLabels[code as RiskLevelCode]
    ?? eventStatusLabels[code as EventStatusCode]
    ?? workOrderStatusLabels[code as WorkOrderStatusCode]
    ?? slaStatusLabels[code as SlaStatusCode]
    ?? commonCodeLabels[code]
    ?? code;
}
