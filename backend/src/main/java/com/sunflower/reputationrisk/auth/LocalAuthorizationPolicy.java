package com.sunflower.reputationrisk.auth;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Enforces department scope on concrete resources; UI filtering is never the authority. */
@Service
@Profile("local")
public class LocalAuthorizationPolicy {
    private final JdbcTemplate jdbc;
    public LocalAuthorizationPolicy(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public boolean canViewEvent(LocalUser user, String eventCode) {
        if (user.globalScope()) return true;
        return user.departmentCodes().stream().anyMatch(department -> count("""
                SELECT COUNT(*) FROM public_opinion_event event
                WHERE event.event_code = ? AND (
                    EXISTS (SELECT 1 FROM work_order work WHERE work.event_id = event.id AND work.primary_department = ?)
                    OR EXISTS (SELECT 1 FROM routing_record route WHERE route.event_id = event.id
                        AND (route.final_primary_department = ? OR JSON_CONTAINS(route.final_assist_departments_json, JSON_QUOTE(?))))
                    OR EXISTS (SELECT 1
                        FROM issue_definition issue
                        JOIN issue_department_mapping mapping ON mapping.issue_id = issue.id
                        JOIN organization_unit unit ON unit.id = mapping.organization_unit_id
                        WHERE issue.issue_code = event.issue_code AND unit.unit_code = ?)
                )
                """, eventCode, department, department, department, department) > 0);
    }

    public boolean canViewWorkOrder(LocalUser user, String workOrderId) {
        if (user.globalScope()) return true;
        return user.departmentCodes().stream().anyMatch(department -> count("""
                SELECT COUNT(*) FROM work_order work
                WHERE work.public_id = ? AND (
                    work.primary_department = ? OR EXISTS (
                        SELECT 1 FROM routing_record route WHERE route.event_id = work.event_id
                        AND JSON_CONTAINS(route.final_assist_departments_json, JSON_QUOTE(?))
                    )
                )
                """, workOrderId, department, department) > 0);
    }

    public void requireEventRead(LocalUser user, String eventCode) { if (!canViewEvent(user, eventCode)) forbidden(); }
    public void requireWorkOrderRead(LocalUser user, String workOrderId) { if (!canViewWorkOrder(user, workOrderId)) forbidden(); }
    public void requireRole(LocalUser user, String... roles) {
        for (String role : roles) if (user.hasRole(role)) return;
        forbidden();
    }
    public void forbidden() { throw new ResponseStatusException(HttpStatus.FORBIDDEN, "当前账户无权访问该资源。"); }
    /** Database errors must never widen department or resource visibility. */
    private long count(String sql, Object... args) {
        try {
            Long value = jdbc.queryForObject(sql, Long.class, args);
            return value == null ? 0 : value;
        } catch (RuntimeException exception) { return 0; }
    }
}
