package com.sunflower.reputationrisk.event.query;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.event.api.EventContentAnalysisResponse;
import com.sunflower.reputationrisk.event.api.EventContentPageResponse;
import com.sunflower.reputationrisk.event.api.EventContentPublisherResponse;
import com.sunflower.reputationrisk.event.api.EventContentResponse;
import com.sunflower.reputationrisk.event.api.EventDataIntegrityException;
import com.sunflower.reputationrisk.event.api.EventDetailResponse;
import com.sunflower.reputationrisk.event.api.EventMachineAnalysisSummaryResponse;
import com.sunflower.reputationrisk.event.api.EventMemberContentStatsResponse;
import com.sunflower.reputationrisk.event.api.EventNotFoundException;
import com.sunflower.reputationrisk.event.api.EventPageResponse;
import com.sunflower.reputationrisk.event.api.EventQueryRequest;
import com.sunflower.reputationrisk.event.api.EventRepresentativeContentResponse;
import com.sunflower.reputationrisk.event.api.EventSummaryResponse;
import com.sunflower.reputationrisk.auth.LocalAuthorizationPolicy;
import com.sunflower.reputationrisk.auth.LocalUser;
import com.sunflower.reputationrisk.event.adjustment.EventAdjustmentResponse;
import com.sunflower.reputationrisk.event.adjustment.EventAdjustmentService;
import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;
import com.sunflower.reputationrisk.opinion.api.PageInfoResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/** Query orchestration for the frozen M3-A materialization. It never writes or invokes aggregation. */
@Service
@Profile({"local", "mock-local"})
public class EventQueryService {
    static final String ANALYSIS_KEY = "llm-analysis-v1";
    static final String AGGREGATION_KEY = "rule-event-cluster-v1";
    private static final DateTimeFormatter API_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
    private static final Set<String> EVENT_STATUSES = Set.of("NEW", "ANALYZED", "REVIEW", "ROUTED", "PROCESSING", "OBSERVING", "CLOSED", "REOPENED");
    private static final Set<String> RISK_LEVELS = Set.of("LOW", "MEDIUM", "HIGH", "CRITICAL");
    private static final Set<String> SENTIMENT_SCOPES = Set.of("NEGATIVE", "POSITIVE", "ALL");
    private static final Set<String> PLATFORMS = Set.of("WEIBO", "XIAOHONGSHU", "DOUYIN", "KUAISHOU", "BAIDU_TIEBA", "ZHIHU", "DAXIANG_NEWS", "HEIMAO", "NATION_12315", "FINANCE_OBSERVER");
    private static final Set<String> EVENT_SORTS = Set.of("lastPublishedAt", "firstPublishedAt", "updatedAt", "currentRiskLevel", "potentialRiskLevel", "contentCount");
    private static final Set<String> CONTENT_SORTS = Set.of("publishedAt", "currentRiskLevel", "potentialRiskLevel");
    private static final Set<String> DIRECTIONS = Set.of("ASC", "DESC");
    private final EventQueryMapper mapper;
    private final ObjectMapper json;
    private final LocalAuthorizationPolicy access;
    private final EventAdjustmentService adjustments;

    public EventQueryService(EventQueryMapper mapper, ObjectMapper json) { this(mapper, json, (LocalAuthorizationPolicy) null, (EventAdjustmentService) null); }
    @Autowired
    public EventQueryService(EventQueryMapper mapper, ObjectMapper json, ObjectProvider<LocalAuthorizationPolicy> access, ObjectProvider<EventAdjustmentService> adjustments) { this(mapper, json, access.getIfAvailable(), adjustments.getIfAvailable()); }
    private EventQueryService(EventQueryMapper mapper, ObjectMapper json, LocalAuthorizationPolicy access, EventAdjustmentService adjustments) { this.mapper = mapper; this.json = json; this.access = access; this.adjustments = adjustments; }

    public EventPageResponse list(EventQueryRequest request) {
        validateEventRequest(request);
        LocalDateTime from = local(request.publishedFrom());
        LocalDateTime to = local(request.publishedTo());
        long total = mapper.countEvents(request.keyword(), request.status(), request.currentRiskLevel(), request.potentialRiskLevel(),
                request.businessCategoryCode(), request.platformCode(), from, to, request.sentimentScope());
        List<EventSummaryResponse> items = mapper.findEvents(request.keyword(), request.status(), request.currentRiskLevel(),
                        request.potentialRiskLevel(), request.businessCategoryCode(), request.platformCode(), from, to, request.sentimentScope(),
                        request.sortBy(), request.sortDirection(), request.pageSize(), offset(request.pageNo(), request.pageSize()))
                .stream().map(this::summary).toList();
        return new EventPageResponse(items, page(request.pageNo(), request.pageSize(), total));
    }

    /** Department-scoped local users are filtered server-side before pagination. */
    public EventPageResponse list(EventQueryRequest request, LocalUser user) {
        if (access == null || user == null || user.globalScope()) return list(request);
        validateEventRequest(request);
        LocalDateTime from = local(request.publishedFrom()); LocalDateTime to = local(request.publishedTo());
        java.util.ArrayList<EventSummaryResponse> visible = new java.util.ArrayList<>(); long offset = 0;
        while (true) {
            List<EventQueryRow> rows = mapper.findEvents(request.keyword(), request.status(), request.currentRiskLevel(), request.potentialRiskLevel(),
                    request.businessCategoryCode(), request.platformCode(), from, to, request.sentimentScope(), request.sortBy(), request.sortDirection(), 100, offset);
            rows.stream().filter(row -> access.canViewEvent(user, row.eventCode())).map(this::summary).forEach(visible::add);
            if (rows.size() < 100) break;
            offset += rows.size();
        }
        int start = Math.min((request.pageNo() - 1) * request.pageSize(), visible.size());
        int end = Math.min(start + request.pageSize(), visible.size());
        return new EventPageResponse(List.copyOf(visible.subList(start, end)), page(request.pageNo(), request.pageSize(), visible.size()));
    }

    public EventDetailResponse get(String eventId) {
        EventQueryRow event = requireEvent(eventId);
        String mergedInto = mapper.findMergedIntoEventCode(event.internalEventId());
        if (mergedInto != null) return mergedDetail(event, mergedInto);
        if (event.contentCount() == null || event.contentCount() < 1) {
            throw new EventDataIntegrityException(eventId, "缺少 PRIMARY_CONTENT 成员或代表内容");
        }
        EventRepresentativeRow representative = mapper.findRepresentative(event.internalEventId());
        EventMemberStatsRow stats = mapper.findMemberStats(event.internalEventId());
        if (representative == null || stats == null || stats.totalCount() == null || stats.totalCount() < 1) {
            throw new EventDataIntegrityException(eventId, "成员内容统计或代表内容缺失");
        }
        long successful = mapper.countSuccessfulLlmAnalyses(event.internalEventId());
        EventSummaryResponse summary = summary(event);
        return new EventDetailResponse(summary.eventId(), summary.eventCode(), summary.title(), summary.summary(), summary.status(),
                summary.businessCategoryCode(), summary.businessCategoryName(), summary.issueCode(), summary.currentRiskLevel(),
                summary.potentialRiskLevel(), summary.riskAssessmentSource(), summary.eventSentiment(), summary.priorityLevel(), summary.contentCount(), summary.platforms(), summary.firstPublishedAt(),
                summary.lastPublishedAt(), summary.representativeContentId(), null, summary.updatedAt(), summary.version(),
                event.summary(), new EventRepresentativeContentResponse(representative.contentId(), representative.title(),
                summarize(representative.contentText()), representative.platformCode(), time(representative.publishedAt())),
                new EventMemberContentStatsResponse(stats.totalCount(), stats.primaryContentCount(), stats.platformCount(),
                        stats.allRelatedContentCount(), stats.allRelatedPlatformCount(), stats.allRelatedPublisherCount()),
                new EventMachineAnalysisSummaryResponse(ANALYSIS_KEY, successful, event.currentRiskLevel(), event.potentialRiskLevel(),
                        decimal(representative.analysisConfidence())), AGGREGATION_KEY, null, time(event.createdAt()), true, null, List.of(), List.of());
    }

    public EventDetailResponse get(String eventId, LocalUser user) { requireRead(user, eventId); EventDetailResponse value=get(eventId); return adjustments==null?value:new EventDetailResponse(value.eventId(),value.eventCode(),value.title(),value.summary(),value.status(),value.businessCategoryCode(),value.businessCategoryName(),value.issueCode(),value.currentRiskLevel(),value.potentialRiskLevel(),value.riskAssessmentSource(),value.eventSentiment(),value.priorityLevel(),value.contentCount(),value.platforms(),value.firstPublishedAt(),value.lastPublishedAt(),value.representativeContentId(),value.primaryDepartment(),value.updatedAt(),value.version(),value.fullSummary(),value.representativeContent(),value.memberContentStats(),value.machineAnalysisSummary(),value.aggregationRuleVersion(),value.humanReview(),value.createdAt(),value.isActive(),value.mergedIntoEventCode(),adjustments.allowedActions(eventId,user),adjustments.records(eventId)); }

    public EventContentPageResponse contents(String eventId, int pageNo, int pageSize, String sortBy, String sortDirection) {
        EventQueryRow event = requireEvent(eventId);
        validateContentSort(sortBy, sortDirection);
        long total = mapper.countContents(event.internalEventId());
        if (total < 1 && mapper.findMergedIntoEventCode(event.internalEventId()) != null) return new EventContentPageResponse(List.of(), page(pageNo,pageSize,0));
        if (total < 1) throw new EventDataIntegrityException(eventId, "缺少 PRIMARY_CONTENT 成员");
        List<EventContentResponse> items = mapper.findContents(event.internalEventId(), sortBy, sortDirection, pageSize, offset(pageNo, pageSize))
                .stream().map(row -> content(row, event)).toList();
        return new EventContentPageResponse(items, page(pageNo, pageSize, total));
    }

    public EventContentPageResponse contents(String eventId, int pageNo, int pageSize, String sortBy, String sortDirection, LocalUser user) {
        requireRead(user, eventId); return contents(eventId, pageNo, pageSize, sortBy, sortDirection);
    }

    private void requireRead(LocalUser user, String eventId) { if (access != null && user != null) access.requireEventRead(user, eventId); }

    private EventQueryRow requireEvent(String eventId) {
        validatePublicEventId(eventId);
        EventQueryRow event = mapper.findEventByEventCode(eventId);
        if (event == null) throw new EventNotFoundException(eventId);
        return event;
    }

    private EventDetailResponse mergedDetail(EventQueryRow event, String target) {
        EventSummaryResponse summary=summary(event);
        return new EventDetailResponse(summary.eventId(),summary.eventCode(),summary.title(),summary.summary(),summary.status(),summary.businessCategoryCode(),summary.businessCategoryName(),summary.issueCode(),summary.currentRiskLevel(),summary.potentialRiskLevel(),summary.riskAssessmentSource(),summary.eventSentiment(),summary.priorityLevel(),0,List.of(),summary.firstPublishedAt(),summary.lastPublishedAt(),null,null,summary.updatedAt(),summary.version(),summary.summary(),null,new EventMemberContentStatsResponse(0,0,0,0,0,0),new EventMachineAnalysisSummaryResponse(ANALYSIS_KEY,0,summary.currentRiskLevel(),summary.potentialRiskLevel(),null),AGGREGATION_KEY,null,time(event.createdAt()),false,target,List.of(),List.of());
    }

    private EventSummaryResponse summary(EventQueryRow row) {
        return new EventSummaryResponse(row.eventId(), row.eventCode(), row.title(), summarize(row.summary()), row.status(),
                row.businessCategoryCode(), row.businessCategoryName(), row.issueCode(), row.currentRiskLevel(), row.potentialRiskLevel(), row.riskAssessmentSource(),
                row.eventSentiment(), row.priorityLevel(), row.contentCount(), platforms(row.platformCodes()), time(row.firstPublishedAt()), time(row.lastPublishedAt()),
                row.representativeContentId(), null, time(row.updatedAt()), row.version());
    }

    private EventContentResponse content(EventContentQueryRow row, EventQueryRow event) {
        String businessCategoryCode = row.businessCategoryCode() == null ? event.businessCategoryCode() : row.businessCategoryCode();
        String issueCode = row.issueCode() == null ? event.issueCode() : row.issueCode();
        EventContentAnalysisResponse analysis = row.analysisId() == null ? null : new EventContentAnalysisResponse(ANALYSIS_KEY, "SUCCESS",
                row.relevanceCode(), row.sentimentCode(), businessCategoryCode, issueCode, row.currentRiskLevel(),
                row.potentialRiskLevel(), decimal(row.analysisConfidence()));
        return new EventContentResponse(row.contentId(), row.title(), summarize(row.contentText()), row.platformCode(), row.platformNatureCode(),
                new EventContentPublisherResponse(row.publisherName(), row.publisherType(), row.publisherVerified(), row.followerCount()),
                time(row.publishedAt()), row.likeCount(), row.favoriteCount(), row.commentCount(), row.repostCount(), analysis,
                row.currentRiskLevel(), row.potentialRiskLevel(), issueCode, row.issueName(), businessCategoryCode, row.businessCategoryName(), row.relationType(),
                decimal(row.aggregationScore()), aggregationReasons(row.aggregationBasis()), Boolean.TRUE.equals(row.representative()));
    }

    private void validateEventRequest(EventQueryRequest request) {
        validateEnum(request.status(), EVENT_STATUSES, "status");
        validateEnum(request.currentRiskLevel(), RISK_LEVELS, "currentRiskLevel");
        validateEnum(request.potentialRiskLevel(), RISK_LEVELS, "potentialRiskLevel");
        validateEnum(request.sentimentScope(), SENTIMENT_SCOPES, "sentimentScope");
        validateEnum(request.platformCode(), PLATFORMS, "platformCode");
        validateEnum(request.sortBy(), EVENT_SORTS, "sortBy");
        validateEnum(request.sortDirection(), DIRECTIONS, "sortDirection");
        if (request.keyword() != null && request.keyword().length() > 256) throw new IllegalArgumentException("keyword length must not exceed 256");
        if (request.publishedFrom() != null && request.publishedTo() != null && request.publishedTo().isBefore(request.publishedFrom())) {
            throw new IllegalArgumentException("publishedTo must not be earlier than publishedFrom");
        }
    }
    private void validateContentSort(String sortBy, String direction) { validateEnum(sortBy, CONTENT_SORTS, "sortBy"); validateEnum(direction, DIRECTIONS, "sortDirection"); }
    private void validateEnum(String value, Set<String> allowed, String field) { if (value != null && !allowed.contains(value)) throw new IllegalArgumentException(field + " is invalid"); }
    private PageInfoResponse page(int pageNo, int pageSize, long total) { return new PageInfoResponse(pageNo, pageSize, total, (int) Math.ceil((double) total / pageSize)); }
    private long offset(int pageNo, int pageSize) { return (long) (pageNo - 1) * pageSize; }
    private LocalDateTime local(java.time.OffsetDateTime time) { return time == null ? null : time.toLocalDateTime(); }
    private String time(LocalDateTime value) { return value == null ? null : value.atOffset(ZoneOffset.ofHours(8)).format(API_TIME); }
    private BigDecimal decimal(BigDecimal value) { return value == null ? null : value.stripTrailingZeros(); }
    private List<String> platforms(String raw) { return raw == null || raw.isBlank() ? List.of() : Arrays.stream(raw.split(",")).sorted().toList(); }
    private String summarize(String text) { if (text == null) return ""; String value = text.replaceAll("\\s+", " ").trim(); return value.length() <= 512 ? value : value.substring(0, 512) + "…"; }
    private List<String> aggregationReasons(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try {
            JsonNode values = json.readTree(raw).path("reasons");
            if (!values.isArray()) return List.of();
            java.util.ArrayList<String> reasons = new java.util.ArrayList<>();
            for (JsonNode value : values) if (value.isTextual()) reasons.add(value.asText());
            return List.copyOf(reasons);
        } catch (JsonProcessingException exception) { throw new EventDataIntegrityException("未知事件", "聚合依据 JSON 无法解析"); }
    }

    private void validatePublicEventId(String eventId) {
        try {
            if (eventId == null || !eventId.startsWith("EVT-")) throw new IllegalArgumentException("eventId is invalid");
            PublicIdCodec.decode(eventId);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("eventId is invalid");
        }
    }
}
