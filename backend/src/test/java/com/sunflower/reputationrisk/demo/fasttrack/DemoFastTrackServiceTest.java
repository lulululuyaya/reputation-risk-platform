package com.sunflower.reputationrisk.demo.fasttrack;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.auth.LocalUser;
import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
class DemoFastTrackServiceTest {
    @Test
    void scopedDashboardUsesPublishedKnowledgeDepartmentCodeColumns() {
        CapturingRepository repo = new CapturingRepository();
        DemoFastTrackService service = new DemoFastTrackService(repo, new DistributedIdGenerator(1), new ObjectMapper());
        LocalUser user = new LocalUser("USR-1", "credit.handler", "", "", "", "周信审", "CREDIT_RISK",
                "信用风险管理部", "DEPARTMENT_RELATED", true, List.of("BUSINESS_HANDLER"), List.of("CREDIT_RISK"));

        Map<String, Object> dashboard = service.dashboard(user);

        assertThat(dashboard).containsKeys("events", "risks", "workOrders", "knowledge", "recentEvents", "recentWorkOrders");
        assertThat(repo.countSql).anySatisfy(sql -> assertThat(sql).contains("case_record WHERE status='PUBLISHED' AND primary_department_code=?"));
        assertThat(repo.countSql).anySatisfy(sql -> assertThat(sql).contains("sop WHERE status='PUBLISHED' AND primary_department_code=?"));
        assertThat(repo.countSql).anySatisfy(sql -> assertThat(sql).contains("s.primary_department_code=?"));
        assertThat(repo.countSql).noneSatisfy(sql -> assertThat(sql).contains("case_record WHERE status='PUBLISHED' AND primary_department=?"));
        assertThat(repo.countSql).noneSatisfy(sql -> assertThat(sql).contains("sop WHERE status='PUBLISHED' AND primary_department=?"));
    }

    @Test
    void listNormalizesHistoricalAndCanonicalPersistenceValuesAtTheApiBoundary() {
        StatusCapturingRepository repo = new StatusCapturingRepository();
        DemoFastTrackService service = new DemoFastTrackService(repo, new DistributedIdGenerator(1), new ObjectMapper());

        Map<String, Object> page = service.workOrders(null, null, null, null, null, null, null, null, 1, 20);

        @SuppressWarnings("unchecked") List<Map<String, Object>> items = (List<Map<String, Object>>) page.get("items");
        assertThat(items).extracting(item -> item.get("status"))
                .containsExactly("ASSIGNED", "ASSIGNED", "IN_PROGRESS", "IN_PROGRESS");
    }

    @Test
    void listFilterIncludesHistoricalAndCanonicalPersistenceValues() {
        StatusCapturingRepository repo = new StatusCapturingRepository();
        DemoFastTrackService service = new DemoFastTrackService(repo, new DistributedIdGenerator(1), new ObjectMapper());

        service.workOrders("ASSIGNED", null, null, null, null, null, null, null, 1, 20);
        assertThat(repo.requestedStatuses).containsExactly("CREATED", "ASSIGNED");

        service.workOrders("IN_PROGRESS", null, null, null, null, null, null, null, 1, 20);
        assertThat(repo.requestedStatuses).containsExactly("PROCESSING", "IN_PROGRESS");

        service.workOrders("COMPLETED", null, null, null, null, null, null, null, 1, 20);
        assertThat(repo.requestedStatuses).containsExactly("COMPLETED");
    }

    private static final class CapturingRepository extends DemoFastTrackRepository {
        private final List<String> countSql = new ArrayList<>();

        private CapturingRepository() {
            super(null);
        }

        @Override
        public long count(String sql, Object... values) {
            countSql.add(sql);
            return 0;
        }

        @Override
        public Map<String, Long> groupedCounts(String sql, Object... args) {
            return Map.of();
        }

        @Override
        public List<Map<String, Object>> recentEvents(String department) {
            return List.of();
        }

        @Override
        public List<Map<String, Object>> recentWorkOrders(String department) {
            return List.of();
        }
    }

    private static final class StatusCapturingRepository extends DemoFastTrackRepository {
        private List<String> requestedStatuses = List.of();

        private StatusCapturingRepository() {
            super(null);
        }

        @Override
        public long workOrderCount(List<String> statuses, String priority, String department, String eventCode, String keyword, String createdFrom, String createdTo) {
            requestedStatuses = List.copyOf(statuses);
            return 4;
        }

        @Override
        public List<Map<String, Object>> workOrders(List<String> statuses, String priority, String department, String eventCode, String keyword, String createdFrom, String createdTo, String order, int size, long offset) {
            requestedStatuses = List.copyOf(statuses);
            return List.of(
                    row("WO-1", "CREATED"),
                    row("WO-2", "ASSIGNED"),
                    row("WO-3", "PROCESSING"),
                    row("WO-4", "IN_PROGRESS"));
        }

        private Map<String, Object> row(String id, String status) {
            return Map.of("public_id", id, "event_code", "EVT-TEST", "event_title", "测试事件", "title", "测试工单", "status", status, "priority", "MEDIUM", "primary_department", "OPERATIONS");
        }
    }
}
