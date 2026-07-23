package com.sunflower.reputationrisk.mock;

import com.sunflower.reputationrisk.infrastructure.persistence.mapper.MockReadMapper;
import com.sunflower.reputationrisk.mock.api.*;
import com.sunflower.reputationrisk.mock.query.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.context.annotation.Profile;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashSet;
import java.util.List;

@Service
@Profile("mock-local")
public class MockReadService {
    public static final String DATA_VERSION = "SUNFLOWER_MOCK_DATA_V1";
    private final MockReadMapper mapper;

    public MockReadService(MockReadMapper mapper) {
        this.mapper = mapper;
    }

    public MockPageResponse<MockOpinionResponse> opinions(int requestedPage, int requestedSize, String keyword,
                                                          String platformCode, String contentTypeCode,
                                                          String groundTruthSentiment, String groundTruthRiskLevel,
                                                          String eventCode) {
        Page page = Page.of(requestedPage, requestedSize);
        long total = mapper.countOpinions(DATA_VERSION, keyword, platformCode, contentTypeCode, groundTruthSentiment, groundTruthRiskLevel, eventCode);
        List<MockOpinionResponse> items = mapper.findOpinions(DATA_VERSION, keyword, platformCode, contentTypeCode, groundTruthSentiment, groundTruthRiskLevel, eventCode, page.size(), page.offset())
                .stream().map(this::toOpinion).toList();
        return new MockPageResponse<>(items, page.number(), page.size(), total);
    }

    public MockOpinionResponse opinion(long id) {
        return toOpinion(requireOpinion(id));
    }

    public List<MockCommentResponse> comments(long opinionId) {
        requireOpinion(opinionId);
        return mapper.findCommentsByOpinionId(opinionId, DATA_VERSION).stream()
                .map(row -> new MockCommentResponse(row.id(), row.parentCommentId(), row.rootCommentId(), row.commentLevel(), row.sourceCommentId(), row.content(), row.publishedAt(), row.publisherName(), row.publisherTypeCode()))
                .toList();
    }

    public List<MockMetricResponse> metrics(long opinionId) {
        requireOpinion(opinionId);
        return mapper.findMetricsByOpinionId(opinionId, DATA_VERSION).stream()
                .map(row -> new MockMetricResponse(row.id(), row.snapshotAt(), row.likeCount(), row.favoriteCount(), row.commentCount(), row.repostCount(), row.shareCount(), row.viewCount()))
                .toList();
    }

    public MockPageResponse<MockEventResponse> events(int requestedPage, int requestedSize, String riskLevel,
                                                       Boolean mediaInvolved, Boolean crossPlatform) {
        Page page = Page.of(requestedPage, requestedSize);
        long total = mapper.countEvents(DATA_VERSION, riskLevel, mediaInvolved, crossPlatform);
        List<MockEventResponse> items = mapper.findEvents(DATA_VERSION, riskLevel, mediaInvolved, crossPlatform, page.size(), page.offset())
                .stream().map(this::toEvent).toList();
        return new MockPageResponse<>(items, page.number(), page.size(), total);
    }

    public MockEventDetailResponse event(long id) {
        MockEventRow event = mapper.findEventById(id, DATA_VERSION);
        if (event == null) throw notFound("mock event", id);
        List<MockEventContentResponse> related = mapper.findEventRelations(id, DATA_VERSION).stream().map(relation ->
                new MockEventContentResponse(relation.relationTypeCode(), propagationStage(relation.relationTypeCode()), relation.primary(), toOpinion(requireOpinion(relation.opinionId())))
        ).toList();
        return new MockEventDetailResponse(toEvent(event), related);
    }

    private MockOpinionRow requireOpinion(long id) {
        MockOpinionRow opinion = mapper.findOpinionById(id, DATA_VERSION);
        if (opinion == null) throw notFound("mock opinion", id);
        return opinion;
    }

    private MockOpinionResponse toOpinion(MockOpinionRow row) {
        MockGroundTruthRow truth = mapper.findGroundTruthByOpinionId(row.id(), DATA_VERSION);
        return new MockOpinionResponse(row.id(), row.sourceContentId(), row.title(), row.contentText(), row.contentTypeCode(),
                row.sourceUrl(), row.mediaTypeCode(), row.publishedAt(), row.collectedAt(),
                new MockPlatformResponse(row.platformCode(), row.platformName(), row.platformNatureCode()),
                new MockPublisherResponse(row.publisherId(), row.publisherName(), row.publisherTypeCode(), row.publisherVerified(), row.followerCount()),
                truth == null ? null : new MockGroundTruthResponse(truth.relevant(), truth.sentimentCode(), truth.stanceCode(), truth.contentTypeCode(), truth.businessTopicCode(), truth.issueCode(), truth.riskTypeJson(), truth.coreAppeal(), truth.needHandling(), truth.currentRiskLevel(), truth.potentialRiskLevel(), truth.trendDirection(), truth.eventId(), truth.primaryDepartment(), truth.assistDepartmentsJson(), truth.manualReviewRequired(), truth.confidence(), truth.labelSourceCode()));
    }

    private MockEventResponse toEvent(MockEventRow row) {
        MockEventStatsRow stats = mapper.findEventStats(row.id(), DATA_VERSION);
        List<String> stages = mapper.findEventRelations(row.id(), DATA_VERSION).stream()
                .map(relation -> propagationStage(relation.relationTypeCode()))
                .collect(java.util.stream.Collectors.collectingAndThen(java.util.stream.Collectors.toCollection(LinkedHashSet::new), List::copyOf));
        long relationCount = zeroIfNull(stats.relationCount());
        long platformCount = zeroIfNull(stats.platformCount());
        long mediaRelationCount = zeroIfNull(stats.mediaRelationCount());
        long officialRelationCount = zeroIfNull(stats.officialRelationCount());
        return new MockEventResponse(row.id(), row.eventCode(), row.eventTitle(), row.eventSummary(), row.businessTopicCode(), row.issueCode(), row.currentRiskLevel(), row.potentialRiskLevel(), row.priorityCode(), row.statusCode(), row.eventStartAt(), row.eventEndAt(), relationCount, platformCount, platformCount > 1, mediaRelationCount > 0, officialRelationCount, stages);
    }

    private String propagationStage(String relationType) {
        return switch (relationType) {
            case "ORIGINAL_POST", "PRIMARY_CONTENT" -> "起始";
            case "CROSS_PLATFORM_REPOST" -> "扩散";
            case "REPOST_PROPAGATION" -> "扩散";
            case "USER_FOLLOW_UP", "DERIVED_DISCUSSION" -> "发酵";
            case "MEDIA_REPORT", "MEDIA_FOLLOW_UP" -> "媒体介入";
            case "OFFICIAL_RESPONSE" -> "官方回应";
            case "FOLLOW_UP_PROGRESS" -> "后续进展";
            case "FOLLOW_UP_DISPOSAL" -> "后续进展";
            default -> "关联内容";
        };
    }

    private ResponseStatusException notFound(String resource, long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, resource + " not found: " + id);
    }

    private long zeroIfNull(Long value) { return value == null ? 0L : value; }

    private record Page(int number, int size) {
        private static Page of(int requestedPage, int requestedSize) {
            int page = Math.max(requestedPage, 1);
            int size = Math.min(Math.max(requestedSize, 1), 100);
            return new Page(page, size);
        }
        private long offset() { return (long) (number - 1) * size; }
    }
}
