package com.sunflower.reputationrisk.opinion.query;

import com.sunflower.reputationrisk.opinion.api.OpinionDetailResponse;
import com.sunflower.reputationrisk.opinion.api.OpinionNotFoundException;
import com.sunflower.reputationrisk.opinion.api.OpinionPageResponse;
import com.sunflower.reputationrisk.opinion.api.OpinionSummaryResponse;
import com.sunflower.reputationrisk.opinion.api.PageInfoResponse;
import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@Profile({"local", "mock-local"})
public class OpinionQueryService {
    private static final DateTimeFormatter API_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSXXX");
    private static final int SUMMARY_LENGTH = 160;
    private final OpinionQueryMapper mapper;

    public OpinionQueryService(OpinionQueryMapper mapper) { this.mapper = mapper; }

    public OpinionPageResponse list(int pageNo, int pageSize, String keyword, String platformCode,
                                    String businessCategoryCode, String currentRiskLevel, String potentialRiskLevel,
                                    String analysisStatus, String eventId, String sort) {
        validateFilterCode(currentRiskLevel, "currentRiskLevel");
        validateFilterCode(potentialRiskLevel, "potentialRiskLevel");
        validateAnalysisStatus(analysisStatus);
        validatePublicId(eventId, "eventId");

        long total = mapper.count(keyword, platformCode, businessCategoryCode, currentRiskLevel, potentialRiskLevel, analysisStatus, eventId);
        List<OpinionSummaryResponse> items = mapper.findPage(keyword, platformCode, businessCategoryCode,
                        currentRiskLevel, potentialRiskLevel, analysisStatus, eventId, normalizeSort(sort), pageSize,
                        (long) (pageNo - 1) * pageSize)
                .stream().map(this::summary).toList();
        return new OpinionPageResponse(items, new PageInfoResponse(pageNo, pageSize, total, (int) Math.ceil((double) total / pageSize)));
    }

    public OpinionDetailResponse get(String contentId) {
        validatePublicId(contentId, "contentId");
        OpinionQueryRow row = mapper.findByPublicId(contentId);
        if (row == null) throw new OpinionNotFoundException(contentId);
        OpinionSummaryResponse summary = summary(row);
        List<OpinionDetailResponse.Comment> comments = mapper.findCommentsByPublicContentId(contentId).stream()
                .map(comment -> new OpinionDetailResponse.Comment(comment.commentId(), comment.parentCommentId(),
                        comment.rootCommentId(), comment.level(), comment.sourceCommentId(), comment.content(),
                        time(comment.publishedAt()), comment.publisherName(), comment.publisherType()))
                .toList();

        OpinionDetailResponse.MetricSnapshot metric = row.metricSnapshotAt() == null ? null
                : new OpinionDetailResponse.MetricSnapshot(time(row.metricSnapshotAt()), row.likeCount(), row.favoriteCount(),
                row.commentCount(), row.repostCount(), row.shareCount(), row.viewCount());
        OpinionDetailResponse.MachineAnalysis analysis = row.analysisId() == null ? null
                : new OpinionDetailResponse.MachineAnalysis(row.analysisId(), row.analysisKey(), row.analysisVersion(),
                row.analysisStatus(), row.relevanceCode(), row.sentimentCode(), row.businessCategoryCode(), row.issueCode(),
                row.currentRiskLevel(), row.potentialRiskLevel(), row.currentRiskScore(), row.potentialRiskScore(),
                row.confidence(), row.manualReviewSuggested(), row.analysisSourceCode(), row.modelName(),
                row.modelVersion(), row.promptVersion(), time(row.analyzedAt()));
        OpinionDetailResponse.EventSummary event = row.eventId() == null ? null
                : new OpinionDetailResponse.EventSummary(row.eventId(), row.eventCode(), row.eventTitle(), row.eventStatus(),
                row.eventCurrentRiskLevel(), row.eventPotentialRiskLevel());

        OpinionDetailResponse.Publisher publisher = row.publisherId() == null ? null
                : new OpinionDetailResponse.Publisher(row.publisherId(), row.sourceAccountId(), row.publisherName(),
                row.publisherType(), row.publisherVerified(), row.followerCount(), row.profileUrl());
        return new OpinionDetailResponse(summary.contentId(), summary.title(), summary.summary(), summary.platformCode(),
                summary.platformName(), summary.platformNatureCode(), summary.publisherName(), summary.publisherType(),
                summary.publisherVerified(), summary.followerCount(), summary.publishedAt(), summary.likeCount(),
                summary.favoriteCount(), summary.commentCount(), summary.shareCount(), summary.isRelevant(),
                summary.businessCategoryCode(), summary.businessCategoryName(), summary.currentRiskLevel(),
                summary.potentialRiskLevel(), summary.analysisStatus(), summary.eventId(), summary.eventStatus(),
                summary.primaryDepartmentCode(), summary.primaryDepartmentName(), row.contentText(), row.sourceUrl(),
                publisher,
                new OpinionDetailResponse.Platform(row.platformCode(), row.platformName(), row.platformNatureCode()),
                comments, metric, analysis, null, event,
                new OpinionDetailResponse.DataSource(row.isSimulated(), row.dataVersion()));
    }

    private OpinionSummaryResponse summary(OpinionQueryRow row) {
        return new OpinionSummaryResponse(row.contentId(), row.title(), summarize(row.contentText()), row.platformCode(),
                row.platformName(), row.platformNatureCode(), row.publisherName(), row.publisherType(),
                row.publisherVerified(), row.followerCount(), time(row.publishedAt()), row.likeCount(), row.favoriteCount(),
                row.commentCount(), row.shareCount(), "RELEVANT".equals(row.relevanceCode()) ? Boolean.TRUE
                        : "IRRELEVANT".equals(row.relevanceCode()) ? Boolean.FALSE : null,
                row.businessCategoryCode(), row.businessCategoryName(), row.currentRiskLevel(), row.potentialRiskLevel(),
                row.analysisStatus(), row.eventId(), row.eventStatus(), null, null);
    }

    private static String summarize(String content) {
        if (content == null || content.isBlank()) return "";
        String normalized = content.replaceAll("\\s+", " ").trim();
        return normalized.length() <= SUMMARY_LENGTH ? normalized : normalized.substring(0, SUMMARY_LENGTH) + "…";
    }

    private static String time(LocalDateTime value) {
        return value == null ? null : value.atOffset(ZoneOffset.ofHours(8)).format(API_TIME);
    }

    private static String normalizeSort(String sort) {
        return switch (sort) {
            case "publishedAt,asc", "publishedAt,desc", "followerCount,desc", "engagement,desc" -> sort;
            default -> throw new IllegalArgumentException("unsupported sort: " + sort);
        };
    }

    private static void validateFilterCode(String value, String field) {
        if (value != null && !List.of("LOW", "MEDIUM", "HIGH", "CRITICAL").contains(value)) {
            throw new IllegalArgumentException(field + " is invalid");
        }
    }

    private static void validateAnalysisStatus(String value) {
        if (value != null && !List.of("NOT_ANALYZED", "PROCESSING", "SUCCESS", "FAILED").contains(value)) {
            throw new IllegalArgumentException("analysisStatus is invalid");
        }
    }

    private static void validatePublicId(String value, String field) {
        if (value == null) return;
        try {
            PublicIdCodec.decode(value);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(field + " must be a public identifier", exception);
        }
    }
}
