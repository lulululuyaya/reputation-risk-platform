import { getData } from './client';
import type { RiskLevelCode } from './contract';

export interface OpinionComment {
  commentId: string;
  parentCommentId: string | null;
  rootCommentId: string | null;
  level: number;
  sourceCommentId: string | null;
  content: string;
  publishedAt: string | null;
  publisherName: string | null;
  publisherType: string | null;
}

export interface OpinionDetail {
  contentId: string;
  title: string | null;
  summary: string;
  platformCode: string;
  platformName: string | null;
  platformNatureCode: string | null;
  publisherName: string | null;
  publisherType: string | null;
  publisherVerified: boolean | null;
  followerCount: number | null;
  publishedAt: string;
  likeCount: number | null;
  favoriteCount: number | null;
  commentCount: number | null;
  shareCount: number | null;
  isRelevant: boolean | null;
  businessCategoryCode: string | null;
  businessCategoryName: string | null;
  currentRiskLevel: RiskLevelCode | null;
  potentialRiskLevel: RiskLevelCode | null;
  analysisStatus: string | null;
  eventId: string | null;
  eventStatus: string | null;
  primaryDepartmentCode: string | null;
  primaryDepartmentName: string | null;
  contentText: string;
  sourceUrl: string | null;
  publisher: {
    publisherId: string;
    sourceAccountId: string | null;
    displayName: string | null;
    publisherType: string | null;
    verified: boolean | null;
    followerCount: number | null;
    profileUrl: string | null;
  } | null;
  platform: {
    platformCode: string;
    platformName: string | null;
    platformNatureCode: string | null;
  };
  comments: OpinionComment[];
  latestMetric: {
    snapshotAt: string;
    likeCount: number | null;
    favoriteCount: number | null;
    commentCount: number | null;
    repostCount: number | null;
    shareCount: number | null;
    viewCount: number | null;
  } | null;
  machineAnalysis: {
    analysisId: string;
    analysisKey: string;
    analysisVersion: number;
    analysisStatus: string;
    relevanceCode: string | null;
    sentimentCode: string | null;
    businessCategoryCode: string | null;
    issueCode: string | null;
    currentRiskLevel: RiskLevelCode | null;
    potentialRiskLevel: RiskLevelCode | null;
    confidence: number | null;
    manualReviewSuggested: boolean | null;
    analysisSourceCode: string | null;
    modelName: string | null;
    modelVersion: string | null;
    promptVersion: string | null;
    analyzedAt: string | null;
  } | null;
  humanReview: null;
  event: {
    eventId: string;
    eventCode: string;
    title: string;
    status: string;
    currentRiskLevel: RiskLevelCode | null;
    potentialRiskLevel: RiskLevelCode | null;
  } | null;
}

export const opinionsApi = {
  get: (opinionId: string) => getData<OpinionDetail>(`/opinions/${opinionId}`),
};
