package com.sunflower.reputationrisk.notification;

import com.sunflower.reputationrisk.auth.LocalUser;
import com.sunflower.reputationrisk.infrastructure.id.DistributedIdGenerator;
import com.sunflower.reputationrisk.infrastructure.id.PublicIdCodec;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Profile("local")
public class NotificationService {
    private final NotificationRepository repository;
    private final DistributedIdGenerator ids;

    public NotificationService(NotificationRepository repository, DistributedIdGenerator ids) {
        this.repository = repository;
        this.ids = ids;
    }

    @Transactional
    public void createForWorkOrder(String workOrderCode, NotificationType type, String dedupSuffix) {
        Map<String, Object> work = repository.workOrderContext(workOrderCode);
        if (work == null) throw new IllegalArgumentException("工单不存在：" + workOrderCode);
        String departmentCode = text(work, "primary_department");
        String departmentName = value(text(work, "department_name"), departmentCode);
        String assignedUser = text(work, "assignee");
        List<String> recipients = repository.eligibleRecipients(departmentCode, assignedUser);
        if (recipients.isEmpty()) return;

        String dedupKey = type.name() + ":" + workOrderCode + ":" + dedupSuffix;
        Long existingId = repository.notificationIdByDedup(dedupKey);
        long notificationId;
        if (existingId != null) {
            notificationId = existingId;
        } else {
            notificationId = ids.nextId();
            String notificationCode = PublicIdCodec.encode("NT", null, notificationId);
            boolean personal = assignedUser != null && !assignedUser.isBlank();
            String title = type == NotificationType.WORK_ORDER_REASSIGNED ? "工单已重新派发" : personal ? "你有一张新的待处理工单" : "新工单已派发";
            String content = type == NotificationType.WORK_ORDER_REASSIGNED
                    ? "工单 " + workOrderCode + " 已重新派发至" + departmentName + "，请查看最新处理要求。"
                    : personal
                    ? "工单 " + workOrderCode + " 已指定由你处理，请查看工单详情和处理要求。"
                    : "工单 " + workOrderCode + " 已派发至" + departmentName + "，涉及“" + safeBrief(text(work, "event_title"), text(work, "issue_code")) + "”，请及时查看。";
            try {
                repository.insertMessage(notificationId, notificationCode, type.name(), "INFO", title, content,
                        "WORK_ORDER", workOrderCode, "/work-orders/" + workOrderCode, type.name(), dedupKey, LocalDateTime.now());
            } catch (DuplicateKeyException duplicate) {
                Long retryId = repository.notificationIdByDedup(dedupKey);
                if (retryId == null) throw duplicate;
                notificationId = retryId;
            }
        }
        for (String recipient : recipients) repository.insertRecipient(ids.nextId(), notificationId, recipient);
    }

    public long unreadCount(LocalUser user) { return repository.unreadCount(requireUser(user).userId()); }

    public List<Map<String, Object>> recent(LocalUser user, int limit, String filter) {
        return repository.recent(requireUser(user).userId(), normalizeLimit(limit), normalizeFilter(filter));
    }

    public Map<String, Object> page(LocalUser user, String filter, int pageNo, int pageSize) {
        String normalizedFilter = normalizeFilter(filter);
        int safePage = Math.max(1, pageNo); int safeSize = Math.min(100, Math.max(1, pageSize));
        long total = repository.total(requireUser(user).userId(), normalizedFilter);
        List<Map<String, Object>> items = repository.page(user.userId(), normalizedFilter, safeSize, (safePage - 1) * safeSize);
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("pageNo", safePage); page.put("pageSize", safeSize); page.put("totalCount", total); page.put("totalPages", (int) Math.ceil((double) total / safeSize));
        return Map.of("items", items, "page", page);
    }

    @Transactional
    public void markRead(LocalUser user, String notificationCode) {
        int updated = repository.markRead(requireUser(user).userId(), notificationCode);
        if (updated == 0) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.NOT_FOUND, "消息不存在或不属于当前用户");
        }
    }

    @Transactional
    public void markAllRead(LocalUser user) { repository.markAllRead(requireUser(user).userId()); }

    private LocalUser requireUser(LocalUser user) { if (user == null || !user.enabled()) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED, "请先登录"); return user; }
    private int normalizeLimit(int value) { return Math.min(8, Math.max(1, value)); }
    private String normalizeFilter(String value) { return List.of("ALL", "UNREAD", "READ").contains(value) ? value : "ALL"; }
    private String text(Map<String, Object> row, String key) { Object value = row.get(key); return value == null ? null : String.valueOf(value); }
    private String value(String value, String fallback) { return value == null || value.isBlank() ? fallback : value; }
    private String safeBrief(String title, String issue) { String value = value(title, issue); return value.length() > 80 ? value.substring(0, 80) : value; }
}
