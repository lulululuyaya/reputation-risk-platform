package com.sunflower.reputationrisk.notification;

import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationServiceTest {
    @Test
    void retriesUseOneMessageAndRecipientsRemainIndependent() {
        CapturingRepository repository = new CapturingRepository();
        NotificationService service = new NotificationService(repository, new DistributedIdGenerator(1));

        service.createForWorkOrder("WO-TEST", NotificationType.WORK_ORDER_ASSIGNED, "CREATE");
        service.createForWorkOrder("WO-TEST", NotificationType.WORK_ORDER_ASSIGNED, "CREATE");

        assertThat(repository.messages).hasSize(1);
        assertThat(repository.recipients).containsExactly("USR-A", "USR-B");
        assertThat(repository.messages.getFirst().get("title")).isEqualTo("新工单已派发");
    }

    @Test
    void assignedUserGetsPersonalCopy() {
        CapturingRepository repository = new CapturingRepository();
        repository.assignedUser = "USR-A";
        NotificationService service = new NotificationService(repository, new DistributedIdGenerator(1));

        service.createForWorkOrder("WO-TEST", NotificationType.WORK_ORDER_ASSIGNED, "CREATE");

        assertThat(repository.messages.getFirst().get("title")).isEqualTo("你有一张新的待处理工单");
        assertThat(repository.messages.getFirst().get("content")).isEqualTo("工单 WO-TEST 已指定由你处理，请查看工单详情和处理要求。");
    }

    private static final class CapturingRepository extends NotificationRepository {
        private final List<Map<String, Object>> messages = new ArrayList<>();
        private final List<String> recipients = new ArrayList<>();
        private String assignedUser;
        private Long existingId;

        private CapturingRepository() { super(null); }
        @Override public Map<String, Object> workOrderContext(String workOrderCode) { return Map.of("primary_department", "CUSTOMER_SERVICE", "assignee", assignedUser == null ? "" : assignedUser, "event_title", "信用卡年费扣收争议", "issue_code", "ANNUAL_FEE", "department_name", "客户服务部"); }
        @Override public List<String> eligibleRecipients(String departmentCode, String assignee) { return assignee == null || assignee.isBlank() ? List.of("USR-A", "USR-B") : List.of(assignee); }
        @Override public Long notificationIdByDedup(String dedupKey) { return existingId; }
        @Override public void insertMessage(long id, String code, String type, String severity, String title, String content, String businessType, String businessCode, String targetRoute, String sourceAction, String dedupKey, java.time.LocalDateTime createdAt) { existingId = id; messages.add(Map.of("title", title, "content", content)); }
        @Override public void insertRecipient(long id, long notificationId, String userId) { if (!recipients.contains(userId)) recipients.add(userId); }
    }
}
