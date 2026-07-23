import { getData, postData } from './client';
import type {
  EventContentPage, EventContentSortField, EventQueryDetail, EventQueryPage, EventQuerySortField,
  EventPlatformCode, EventSentimentScope, EventStatusCode, RiskLevelCode, SortDirection, EventAdjustmentPreview, EventAdjustmentResult,
} from './contract';

export interface EventListQuery {
  pageNo?: number;
  pageSize?: number;
  keyword?: string;
  status?: EventStatusCode;
  currentRiskLevel?: RiskLevelCode;
  potentialRiskLevel?: RiskLevelCode;
  businessCategoryCode?: string;
  platformCode?: EventPlatformCode;
  publishedFrom?: string;
  publishedTo?: string;
  sentimentScope?: EventSentimentScope;
  sortBy?: EventQuerySortField;
  sortDirection?: SortDirection;
}

export interface EventContentsQuery {
  pageNo?: number;
  pageSize?: number;
  sortBy?: EventContentSortField;
  sortDirection?: SortDirection;
}

const eventStatuses = new Set<EventStatusCode>(['NEW', 'ANALYZED', 'REVIEW', 'ROUTED', 'PROCESSING', 'OBSERVING', 'CLOSED', 'REOPENED']);
const riskLevels = new Set<RiskLevelCode>(['LOW', 'MEDIUM', 'HIGH', 'CRITICAL']);
const platformCodes = new Set<EventPlatformCode>(['WEIBO', 'XIAOHONGSHU', 'DOUYIN', 'KUAISHOU', 'BAIDU_TIEBA', 'ZHIHU', 'DAXIANG_NEWS', 'HEIMAO', 'NATION_12315', 'FINANCE_OBSERVER']);
const eventSorts = new Set<EventQuerySortField>(['lastPublishedAt', 'firstPublishedAt', 'updatedAt', 'currentRiskLevel', 'potentialRiskLevel', 'contentCount']);
const contentSorts = new Set<EventContentSortField>(['publishedAt', 'currentRiskLevel', 'potentialRiskLevel']);
const directions = new Set<SortDirection>(['ASC', 'DESC']);
const sentimentScopes = new Set<EventSentimentScope>(['NEGATIVE', 'POSITIVE', 'ALL']);

function queryParams(query: object) {
  return Object.fromEntries(Object.entries(query).filter(([, value]) => value !== undefined && value !== '')) as Record<string, string | number>;
}
function page(value: unknown, fallback: number) { const maximum = fallback === 20 ? 100 : Number.MAX_SAFE_INTEGER; return typeof value === 'number' && Number.isInteger(value) && value > 0 && value <= maximum ? value : fallback; }
function string(value: unknown, maximum?: number) { const result = typeof value === 'string' ? value.trim() : ''; return result && (!maximum || result.length <= maximum) ? result : undefined; }
function valueOf<T extends string>(value: unknown, values: Set<T>) { return typeof value === 'string' && values.has(value as T) ? value as T : undefined; }
function timestamp(value: unknown) { return typeof value === 'string' && !Number.isNaN(Date.parse(value)) ? value : undefined; }

export function normalizedEventListQuery(query: EventListQuery = {}): Record<string, string | number> {
  const publishedFrom = timestamp(query.publishedFrom); const candidatePublishedTo = timestamp(query.publishedTo);
  const publishedTo = publishedFrom && candidatePublishedTo && candidatePublishedTo < publishedFrom ? undefined : candidatePublishedTo;
  return queryParams({
    pageNo: page(query.pageNo, 1), pageSize: page(query.pageSize, 20), keyword: string(query.keyword, 256), status: valueOf(query.status, eventStatuses),
    currentRiskLevel: valueOf(query.currentRiskLevel, riskLevels), potentialRiskLevel: valueOf(query.potentialRiskLevel, riskLevels), businessCategoryCode: string(query.businessCategoryCode, 64),
    platformCode: valueOf(query.platformCode, platformCodes), publishedFrom, publishedTo,
    sentimentScope: valueOf(query.sentimentScope, sentimentScopes) ?? 'NEGATIVE',
    sortBy: valueOf(query.sortBy, eventSorts) ?? 'lastPublishedAt', sortDirection: valueOf(query.sortDirection, directions) ?? 'DESC',
  });
}
export function normalizedEventContentsQuery(query: EventContentsQuery = {}): Record<string, string | number> {
  return queryParams({ pageNo: page(query.pageNo, 1), pageSize: page(query.pageSize, 20), sortBy: valueOf(query.sortBy, contentSorts) ?? 'publishedAt', sortDirection: valueOf(query.sortDirection, directions) ?? 'ASC' });
}

export const eventsApi = {
  list: (query: EventListQuery = {}) => getData<EventQueryPage>('/events', normalizedEventListQuery(query)),
  get: (eventId: string) => getData<EventQueryDetail>(`/events/${eventId}`),
  contents: (eventId: string, query: EventContentsQuery = {}) => getData<EventContentPage>(`/events/${eventId}/contents`, normalizedEventContentsQuery(query)),
  splitPreview: (eventId: string, body: { contentCodes: string[]; newEventTitle?: string; reason: string; expectedVersion: number; idempotencyKey: string }) => postData<EventAdjustmentPreview, typeof body>(`/events/${eventId}/split/preview`, body),
  split: (eventId: string, body: { contentCodes: string[]; newEventTitle?: string; reason: string; expectedVersion: number; idempotencyKey: string }) => postData<EventAdjustmentResult, typeof body>(`/events/${eventId}/split`, body),
  mergePreview: (body: { targetEventCode: string; sourceEventCodes: string[]; reason: string; expectedVersions: Record<string, number>; idempotencyKey: string }) => postData<EventAdjustmentPreview, typeof body>('/events/merge/preview', body),
  merge: (body: { targetEventCode: string; sourceEventCodes: string[]; reason: string; expectedVersions: Record<string, number>; idempotencyKey: string }) => postData<EventAdjustmentResult, typeof body>('/events/merge', body),
  trendTimeline: (eventId: string) => getData<EventTrendTimeline>(`/events/${eventId}/metrics/timeline`),
  latestPrediction: (eventId: string) => getData<EventTrendPrediction>(`/events/${eventId}/prediction/latest`),
  recalculatePrediction: (eventId: string) => postData<EventTrendPrediction, Record<string, never>>(`/events/${eventId}/prediction/recalculate`, {}),
};

export interface EventTrendPoint { time:string; likeCount:number; commentCount:number; shareCount:number; viewCount:number; contentCount:number; newContentCount:number; platformCount:number; negativeRatio:number; mediaCount:number; kolCount:number; }
export interface EventTrendTimeline { eventCode:string; dataStartTime:string|null; dataEndTime:string|null; lastUpdatedAt:string|null; dataCompleteness:number; points:EventTrendPoint[]; }
export interface EventTrendPrediction { eventCode:string; trendDirection:'DECREASING'|'STABLE'|'SLOW_RISING'|'RAPID_RISING'|'REBOUNDING'|'INSUFFICIENT_DATA'; escalationProbability:number|null; predictionConfidence:number; predictionWindowHours:number; predictedReasons:string[]; predictionTime:string; dataStartTime:string|null; dataEndTime:string|null; snapshotCount:number; ruleVersion:string; dataCompleteness:number; insufficientDataReason:string|null; }
