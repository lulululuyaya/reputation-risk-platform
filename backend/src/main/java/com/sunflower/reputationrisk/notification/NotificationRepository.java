package com.sunflower.reputationrisk.notification;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.context.annotation.Profile;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
@Profile("local")
public class NotificationRepository {
    private final JdbcTemplate jdbc;

    public NotificationRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<String> eligibleRecipients(String departmentCode, String assignedUser) {
        if (assignedUser != null && !assignedUser.isBlank()) {
            return jdbc.queryForList("""
                    SELECT account.user_id FROM local_user_account account
                    WHERE account.enabled=1 AND (account.user_id=? OR account.login_name=?)
                      AND NOT EXISTS (SELECT 1 FROM local_user_role role WHERE role.user_id=account.user_id AND role.role_code IN ('SYSTEM_ADMIN','TECHNICAL_READONLY'))
                    """, String.class, assignedUser, assignedUser);
        }
        return jdbc.queryForList("""
                SELECT DISTINCT account.user_id FROM local_user_account account
                JOIN local_user_scope_department scope ON scope.user_id=account.user_id AND scope.department_code=?
                WHERE account.enabled=1
                  AND EXISTS (SELECT 1 FROM local_user_role role WHERE role.user_id=account.user_id AND role.role_code IN ('BUSINESS_HANDLER','CONSUMER_PROTECTION','BRAND_PR','LEGAL_COMPLIANCE'))
                  AND NOT EXISTS (SELECT 1 FROM local_user_role role WHERE role.user_id=account.user_id AND role.role_code IN ('SYSTEM_ADMIN','TECHNICAL_READONLY'))
                ORDER BY account.user_id
                """, String.class, departmentCode);
    }

    public Map<String, Object> workOrderContext(String workOrderCode) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT work.public_id, work.primary_department, work.assignee,
                       event.event_title, event.issue_code, department.department_name
                FROM work_order work
                JOIN public_opinion_event event ON event.id=work.event_id
                LEFT JOIN demo_department department ON department.department_code=work.primary_department
                WHERE work.public_id=?
                """, workOrderCode);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    public Long notificationIdByDedup(String dedupKey) {
        List<Long> rows = jdbc.queryForList("SELECT id FROM notification_message WHERE dedup_key=?", Long.class, dedupKey);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    public void insertMessage(long id, String code, String type, String severity, String title, String content,
                              String businessType, String businessCode, String targetRoute, String sourceAction,
                              String dedupKey, LocalDateTime createdAt) {
        jdbc.update("""
                INSERT INTO notification_message
                    (id,notification_code,notification_type,severity,title,content,business_type,business_code,target_route,source_action,dedup_key,created_at)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
                """, id, code, type, severity, title, content, businessType, businessCode, targetRoute, sourceAction, dedupKey, createdAt);
    }

    public void insertRecipient(long id, long notificationId, String userId) {
        jdbc.update("""
                INSERT INTO notification_recipient (id,notification_id,recipient_user_id,read_status)
                VALUES (?,?,?,'UNREAD') ON DUPLICATE KEY UPDATE recipient_user_id=VALUES(recipient_user_id)
                """, id, notificationId, userId);
    }

    public long unreadCount(String userId) {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM notification_recipient WHERE recipient_user_id=? AND read_status='UNREAD'", Long.class, userId);
        return count == null ? 0 : count;
    }

    public List<Map<String, Object>> recent(String userId, int limit, String filter) {
        String status = "ALL".equals(filter) ? "" : " AND recipient.read_status=?";
        String sql = """
                SELECT message.notification_code, message.notification_type, message.severity, message.title, message.content,
                       message.business_type, message.business_code, message.target_route, message.source_action,
                       recipient.read_status, recipient.read_at, message.created_at
                FROM notification_recipient recipient
                JOIN notification_message message ON message.id=recipient.notification_id
                WHERE recipient.recipient_user_id=?
                """ + status + " ORDER BY message.created_at DESC, message.id DESC LIMIT ?";
        return "ALL".equals(filter) ? jdbc.queryForList(sql, userId, limit) : jdbc.queryForList(sql, userId, filter, limit);
    }

    public long total(String userId, String filter) {
        String status = "ALL".equals(filter) ? "" : " AND read_status=?";
        Long value = "ALL".equals(filter)
                ? jdbc.queryForObject("SELECT COUNT(*) FROM notification_recipient WHERE recipient_user_id=?", Long.class, userId)
                : jdbc.queryForObject("SELECT COUNT(*) FROM notification_recipient WHERE recipient_user_id=?" + status, Long.class, userId, filter);
        return value == null ? 0 : value;
    }

    public List<Map<String, Object>> page(String userId, String filter, int size, int offset) {
        String status = "ALL".equals(filter) ? "" : " AND recipient.read_status=?";
        String sql = """
                SELECT message.notification_code, message.notification_type, message.severity, message.title, message.content,
                       message.business_type, message.business_code, message.target_route, message.source_action,
                       recipient.read_status, recipient.read_at, message.created_at
                FROM notification_recipient recipient
                JOIN notification_message message ON message.id=recipient.notification_id
                WHERE recipient.recipient_user_id=?
                """ + status + " ORDER BY message.created_at DESC, message.id DESC LIMIT ? OFFSET ?";
        return "ALL".equals(filter) ? jdbc.queryForList(sql, userId, size, offset) : jdbc.queryForList(sql, userId, filter, size, offset);
    }

    public int markRead(String userId, String code) {
        return jdbc.update("""
                UPDATE notification_recipient recipient JOIN notification_message message ON message.id=recipient.notification_id
                SET recipient.read_status='READ', recipient.read_at=COALESCE(recipient.read_at,CURRENT_TIMESTAMP(3)), recipient.updated_at=CURRENT_TIMESTAMP(3)
                WHERE recipient.recipient_user_id=? AND message.notification_code=?
                """, userId, code);
    }

    public int markAllRead(String userId) {
        return jdbc.update("UPDATE notification_recipient SET read_status='READ', read_at=COALESCE(read_at,CURRENT_TIMESTAMP(3)), updated_at=CURRENT_TIMESTAMP(3) WHERE recipient_user_id=? AND read_status='UNREAD'", userId);
    }
}
