package com.sunflower.reputationrisk.demo.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DemoWorkflowServiceStatusCompatibilityTest {
    @Test
    void createsAndUpdatesCanonicalStatusesWhilePersistingLegacyValues() {
        CapturingRepository repository = new CapturingRepository();
        DemoWorkflowService service = new DemoWorkflowService(repository, new DistributedIdGenerator(1), new ObjectMapper());

        Map<String, Object> created = service.createWorkOrder("EVT-TEST", Map.of("priority", "MEDIUM"), "TEST_OPERATOR");

        assertThat(repository.persistedStatus).isEqualTo("CREATED");
        assertThat(created.get("status")).isEqualTo("ASSIGNED");

        Map<String, Object> accepted = service.accept(String.valueOf(created.get("workOrderId")), "TEST_OPERATOR");
        assertThat(repository.persistedStatus).isEqualTo("ACCEPTED");
        assertThat(accepted.get("status")).isEqualTo("ACCEPTED");

        Map<String, Object> started = service.start(String.valueOf(created.get("workOrderId")), "TEST_OPERATOR");

        assertThat(repository.persistedStatus).isEqualTo("PROCESSING");
        assertThat(started.get("status")).isEqualTo("IN_PROGRESS");
    }

    private static final class CapturingRepository extends DemoWorkflowRepository {
        private String publicId;
        private String persistedStatus;

        private CapturingRepository() {
            super(null);
        }

        @Override
        public Map<String, Object> event(String eventCode) {
            return Map.of("id", 101L, "event_code", eventCode, "issue_code", "ISSUE_01", "current_risk_level", "MEDIUM", "potential_risk_level", "MEDIUM");
        }

        @Override
        public Map<String, Object> routing(long eventId) {
            return Map.of("id", 201L, "final_primary_department", "OPERATIONS");
        }

        @Override
        public Map<String, Object> risk(long eventId) {
            return null;
        }

        @Override
        public Map<String, Object> defaultFor(String eventCode) {
            return null;
        }

        @Override
        public void insertWorkOrder(long id, String workOrderId, long eventId, Long routingId, String title, String department, String status, String priority, String requirement) {
            publicId = workOrderId;
            persistedStatus = status;
        }

        @Override
        public Map<String, Object> workOrder(String workOrderId) {
            return Map.of(
                    "id", 301L,
                    "public_id", publicId == null ? workOrderId : publicId,
                    "event_id", 101L,
                    "title", "测试工单",
                    "primary_department", "OPERATIONS",
                    "status", persistedStatus,
                    "priority", "MEDIUM",
                    "created_at", LocalDateTime.of(2026, 7, 23, 10, 0),
                    "updated_at", LocalDateTime.of(2026, 7, 23, 10, 0));
        }

        @Override
        public void updateWorkOrder(long id, String status, String assignee, LocalDateTime acceptedAt, LocalDateTime completedAt) {
            persistedStatus = status;
        }

        @Override
        public Map<String, Object> state(long eventId) {
            return null;
        }

        @Override
        public void insertState(long id, String stateId, long eventId, String status) {
        }

        @Override
        public void updateState(long eventId, String status) {
        }

        @Override
        public void insertLog(long id, String logId, long eventId, String type, String summary, String operator, String related) {
        }
    }
}
