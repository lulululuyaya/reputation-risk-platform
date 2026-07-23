import { describe, expect, it } from 'vitest';
import { adjustmentVisible } from '../components/EventCorrectionPanel';
import type { EventQueryDetail } from '../api/contract';

const event = (actions: EventQueryDetail['allowedActions']): EventQueryDetail => ({
  eventId: 'EVT-0000000000001', eventCode: 'EVT-0000000000001', title: '测试事件', summary: '', fullSummary: '', status: 'REVIEW', businessCategoryCode: 'CARD', businessCategoryName: null, issueCode: null,
  currentRiskLevel: 'LOW', potentialRiskLevel: 'LOW', riskAssessmentSource: 'AGGREGATION_SUMMARY', eventSentiment: 'NEGATIVE', priorityLevel: 'LOW', contentCount: 2, platforms: [], firstPublishedAt: '', lastPublishedAt: '', representativeContentId: '', primaryDepartment: null, updatedAt: '', version: 1,
  representativeContent: { contentId: '', title: null, textSummary: '', platformCode: 'WEIBO', publishedAt: '' }, memberContentStats: { totalCount: 2, primaryContentCount: 2, platformCount: 1, allRelatedContentCount: 2, allRelatedPlatformCount: 1, allRelatedPublisherCount: 1 }, machineAnalysisSummary: { analysisKey: 'llm-analysis-v1', successfulContentCount: 0, currentRiskLevel: 'LOW', potentialRiskLevel: 'LOW', confidence: null }, aggregationRuleVersion: 'rule-event-cluster-v1', humanReview: null, createdAt: '', allowedActions: actions,
});

describe('事件纠正按钮', () => {
  it('只以服务端 allowedActions 显示', () => {
    expect(adjustmentVisible(event([{ code: 'SPLIT_EVENT', enabled: true, disabledReasonCode: null, requiredInput: [] }]), 'SPLIT_EVENT')).toBe(true);
    expect(adjustmentVisible(event([{ code: 'SPLIT_EVENT', enabled: false, disabledReasonCode: 'INVALID_RESOURCE_STATE', requiredInput: [] }]), 'SPLIT_EVENT')).toBe(false);
    expect(adjustmentVisible(event([]), 'MERGE_EVENT')).toBe(false);
  });
});
