package com.sunflower.reputationrisk.mock;

import com.sunflower.reputationrisk.mock.api.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class MockReadControllerTest {
    @Mock private MockReadService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() { mockMvc = MockMvcBuilders.standaloneSetup(new MockReadController(service)).build(); }

    @Test
    void exposesEveryMockReadEndpoint() throws Exception {
        MockOpinionResponse opinion = new MockOpinionResponse(101L, "CONTENT-101", "标题", "正文", "USER_COMPLAINT", "https://mock.example/101", "TEXT", null, null,
                new MockPlatformResponse("WEIBO", "新浪微博", "SOCIAL_MEDIA"), new MockPublisherResponse(201L, "用户_0001", "NORMAL_USER", false, 1L),
                new MockGroundTruthResponse(true, "负向", "批评", "USER_COMPLAINT", "信用卡年费", "ISSUE_01", "[]", "模拟诉求", true, "中风险", "高风险", "上升", 301L, "卡产品运营部", "[]", true, null, "SIMULATED_GROUND_TRUTH"));
        MockEventResponse event = new MockEventResponse(301L, "EVT-20260720-001", "事件", "摘要", "信用卡年费", "ISSUE_01", "中风险", "高风险", "P2", "MONITORING", null, null, 1, 1, false, false, 0, List.of("起始"));
        when(service.opinions(anyInt(), anyInt(), any(), any(), any(), any(), any(), any())).thenReturn(new MockPageResponse<>(List.of(opinion), 1, 20, 1));
        when(service.opinion(101L)).thenReturn(opinion);
        when(service.comments(101L)).thenReturn(List.of(new MockCommentResponse(401L, null, null, 1, "COMMENT-401", "评论", null, "用户_0002", "NORMAL_USER")));
        when(service.metrics(101L)).thenReturn(List.of(new MockMetricResponse(501L, null, 1L, 1L, 1L, 1L, 1L, 1L)));
        when(service.events(anyInt(), anyInt(), any(), any(), any())).thenReturn(new MockPageResponse<>(List.of(event), 1, 20, 1));
        when(service.event(301L)).thenReturn(new MockEventDetailResponse(event, List.of(new MockEventContentResponse("ORIGINAL_POST", "起始", true, opinion))));

        mockMvc.perform(get("/api/v1/mock/opinions")).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].groundTruth.sentiment").value("负向"));
        mockMvc.perform(get("/api/v1/mock/opinions/101")).andExpect(status().isOk()).andExpect(jsonPath("$.groundTruth.labelSource").value("SIMULATED_GROUND_TRUTH"));
        mockMvc.perform(get("/api/v1/mock/opinions/101/comments")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(401));
        mockMvc.perform(get("/api/v1/mock/opinions/101/metrics")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(501));
        mockMvc.perform(get("/api/v1/mock/events")).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].eventCode").value("EVT-20260720-001"));
        mockMvc.perform(get("/api/v1/mock/events/301")).andExpect(status().isOk()).andExpect(jsonPath("$.relatedOpinions[0].propagationStage").value("起始"));
    }
}
