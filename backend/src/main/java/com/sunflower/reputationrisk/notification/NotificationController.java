package com.sunflower.reputationrisk.notification;

import com.sunflower.reputationrisk.auth.LocalAuthContext;
import com.sunflower.reputationrisk.auth.LocalUser;
import com.sunflower.reputationrisk.opinion.api.ApiSuccessResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@Profile("local")
@RequestMapping("/api/v1/notifications")
public class NotificationController {
    private final NotificationService service;
    public NotificationController(NotificationService service) { this.service = service; }

    @GetMapping("/unread-count")
    public ApiSuccessResponse<Map<String, Object>> unreadCount(HttpServletRequest request) {
        LocalUser user = LocalAuthContext.current(request);
        return ApiSuccessResponse.ok(Map.of("unreadCount", service.unreadCount(user)));
    }

    @GetMapping("/recent")
    public ApiSuccessResponse<java.util.List<Map<String, Object>>> recent(@RequestParam(defaultValue = "8") int limit, HttpServletRequest request) {
        return ApiSuccessResponse.ok(service.recent(LocalAuthContext.current(request), limit, "ALL"));
    }

    @GetMapping
    public ApiSuccessResponse<Map<String, Object>> page(@RequestParam(defaultValue = "ALL") String filter,
                                                        @RequestParam(defaultValue = "1") int pageNo,
                                                        @RequestParam(defaultValue = "20") int pageSize,
                                                        HttpServletRequest request) {
        return ApiSuccessResponse.ok(service.page(LocalAuthContext.current(request), filter, pageNo, pageSize));
    }

    @PatchMapping("/{notificationCode}/read")
    public ApiSuccessResponse<Map<String, Object>> read(@PathVariable String notificationCode, HttpServletRequest request) {
        service.markRead(LocalAuthContext.current(request), notificationCode);
        return ApiSuccessResponse.ok(Map.of("notificationCode", notificationCode, "read", true));
    }

    @PostMapping("/read-all")
    public ApiSuccessResponse<Map<String, Object>> readAll(HttpServletRequest request) {
        service.markAllRead(LocalAuthContext.current(request));
        return ApiSuccessResponse.ok(Map.of("readAll", true));
    }
}
