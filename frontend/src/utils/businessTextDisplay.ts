const priorityLabels: Record<string, string> = { LOW: '低', NORMAL: '普通', MEDIUM: '中等', HIGH: '高', PRIORITY: '优先处理', URGENT: '紧急', CRITICAL: '重大', EMERGENCY: '紧急' };
const relationLabels: Record<string, string> = { PRIMARY_CONTENT: '主要舆情内容', RELATED_CONTENT: '关联舆情内容', SUPPORTING_CONTENT: '辅助舆情内容', COMMENT: '评论内容', REPOST: '转发内容', SOURCE_CONTENT: '来源内容' };
const matchReasonLabels: Record<string, string> = { 'issueCode 完全匹配': '业务问题编码完全匹配', 'businessCategory 匹配': '业务分类匹配', 'riskLevel 匹配': '风险等级匹配', 'departmentCode 匹配': '责任部门匹配', 'vector similarity': '语义相似度匹配', ISSUE_CODE_MATCH: '业务问题编码一致', BUSINESS_CATEGORY_MATCH: '业务分类一致' };
export const getPriorityLabel = (value?: string | null) => value ? priorityLabels[value] ?? value : '暂无';
export const getRelationTypeLabel = (value?: string | null) => value ? relationLabels[value] ?? value : '暂无';
export const getMatchReasonLabel = (value?: string | null) => value ? matchReasonLabels[value] ?? value : '暂无';
export function normalizeBusinessTitle(value?: string | null) { return (value ?? '暂无标题').replace(/\[Demo SOP\]/g, '【演示 SOP】').replace(/【Demo SOP】/g, '【演示 SOP】').replace(/\bDemo CASE\b/g, '演示案例'); }
export function normalizeBusinessDisplayText(value?: string | null) { return (value ?? '').replace(/\bPRIMARY_CONTENT\b/g, '主要舆情内容').replace(/issueCode 完全匹配/g, '业务问题编码完全匹配'); }
