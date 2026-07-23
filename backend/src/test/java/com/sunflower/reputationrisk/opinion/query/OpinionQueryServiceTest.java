package com.sunflower.reputationrisk.opinion.query;

import com.sunflower.reputationrisk.opinion.api.OpinionDetailResponse;
import com.sunflower.reputationrisk.opinion.api.OpinionPageResponse;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OpinionQueryServiceTest {

    @Test
    void mapsLatestEffectiveAnalysisAndKeepsUnimplementedReviewAndRouteFieldsNull() {
        OpinionQueryMapper mapper = mock(OpinionQueryMapper.class);
        OpinionQueryService service = new OpinionQueryService(mapper);
        OpinionQueryRow row = row();
        when(mapper.count(any(), any(), any(), any(), any(), any(), any())).thenReturn(1L);
        when(mapper.findPage(any(), any(), any(), any(), any(), any(), any(), any(), anyInt(), anyLong())).thenReturn(List.of(row));
        when(mapper.findByPublicId("OPN-WEIBO-0000000009RH1")).thenReturn(row);
        when(mapper.findCommentsByPublicContentId("OPN-WEIBO-0000000009RH1")).thenReturn(List.of());

        OpinionPageResponse page = service.list(1, 20, null, null, null, null, null, null, null, "publishedAt,desc");
        assertThat(page.items()).singleElement().satisfies(item -> {
            assertThat(item.contentId()).isEqualTo("OPN-WEIBO-0000000009RH1");
            assertThat(item.currentRiskLevel()).isEqualTo("HIGH");
            assertThat(item.eventId()).isNull();
            assertThat(item.eventStatus()).isNull();
            assertThat(item.primaryDepartmentCode()).isNull();
            assertThat(item.publishedAt()).isEqualTo("2026-07-20T10:30:00.000+08:00");
        });

        OpinionDetailResponse detail = service.get("OPN-WEIBO-0000000009RH1");
        assertThat(detail.machineAnalysis()).isNotNull();
        assertThat(detail.machineAnalysis().analysisStatus()).isEqualTo("SUCCESS");
        assertThat(detail.humanReview()).isNull();
        assertThat(detail.event()).isNull();
        assertThat(detail.dataSource().dataVersion()).isEqualTo("SUNFLOWER_MOCK_DATA_V2");
    }

    private OpinionQueryRow row() {
        LocalDateTime time = LocalDateTime.of(2026, 7, 20, 10, 30);
        return new OpinionQueryRow(
                "OPN-WEIBO-0000000009RH1", "信用卡催收争议", "这是用于列表摘要的正文内容。", "https://example.invalid/content/10001", "SRC-10001", time,
                "WEIBO", "微博", "SOCIAL_MEDIA", "PUB-WEIBO-000000000KHJ1", "ACCOUNT-20001", "用户A", "INDIVIDUAL", false,
                12000L, "https://example.invalid/account/20001", time, 320L, 42L, 96L, 12L, 18L, 10000L,
                "SUCCESS", "ANL-000000000EM61", "llm-analysis-v1", 2, "RELEVANT", "NEGATIVE", "COLLECTION", "催收", "ISSUE_09",
                "HIGH", "HIGH", new BigDecimal("72.00"), new BigDecimal("85.00"), new BigDecimal("0.81"), true,
                "MODEL_ASSISTED", "approved-model", "2026-07", "content-analysis-agent-v1", time,
                null, null, null, null, null, null, false, "SUNFLOWER_MOCK_DATA_V2"
        );
    }
}
