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
}
