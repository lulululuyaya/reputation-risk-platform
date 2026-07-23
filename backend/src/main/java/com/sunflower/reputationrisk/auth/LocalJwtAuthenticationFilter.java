package com.sunflower.reputationrisk.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sunflower.reputationrisk.opinion.api.ApiErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@SuppressWarnings("NullableProblems")
final class LocalJwtAuthenticationFilter extends OncePerRequestFilter {
    private final LocalAuthService auth;
    private final LocalAuthorizationPolicy access;
    private final ObjectMapper json;

    LocalJwtAuthenticationFilter(LocalAuthService auth, LocalAuthorizationPolicy access, ObjectMapper json) { this.auth = auth; this.access = access; this.json = json; }

    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/api/v1/") || path.equals("/api/v1/auth/login") || path.equals("/api/v1/auth/demo-accounts");
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) { reject(response); return; }
        try {
            LocalUser principal = auth.authenticate(authorization.substring("Bearer ".length()).trim());
            authorize(request, principal);
            request.setAttribute(LocalAuthContext.ATTRIBUTE, principal);
            chain.doFilter(new AuthenticatedRequest(request, principal.loginName()), response);
        } catch (ResponseStatusException exception) { forbidden(response); }
        catch (RuntimeException exception) { reject(response); }
    }

    private void reject(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED); response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), ApiErrorResponse.of("AUTHENTICATION_REQUIRED", "请先登录后再访问数据。", List.of()));
    }

    private void forbidden(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN); response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), ApiErrorResponse.of("ACCESS_DENIED", "当前账户无权访问该资源。", List.of()));
    }

    private void authorize(HttpServletRequest request, LocalUser principal) {
        String method = request.getMethod(); String path = request.getRequestURI();
        String[] parts = path.split("/");
        if (parts.length >= 5 && "events".equals(parts[3]) && parts[4].startsWith("EVT-")) {
            access.requireEventRead(principal, parts[4]);
            if (!"GET".equals(method)) {
                String action = parts.length >= 6 ? parts[5] : "";
                if ("reviews".equals(action)) access.requireRole(principal, "OPINION_ANALYST", "RISK_REVIEWER");
                else if ("prediction".equals(action)) access.requireRole(principal, "OPINION_ANALYST", "RISK_REVIEWER");
                else if ("routing".equals(action) || "work-orders".equals(action)) access.requireRole(principal, "OPINION_ANALYST");
                else if ("observe".equals(action) || "close".equals(action) || "reopen".equals(action)) access.requireRole(principal, "OPINION_ANALYST", "MANAGER");
                else if ("knowledge-candidates".equals(action)) access.requireRole(principal, "OPINION_ANALYST", "BUSINESS_HANDLER", "CONSUMER_PROTECTION", "BRAND_PR", "MANAGER");
                else if ("handling-recommendations".equals(action) || "multi-agent-assessments".equals(action)) access.requireRole(principal, "OPINION_ANALYST", "RISK_REVIEWER", "BUSINESS_HANDLER", "CONSUMER_PROTECTION", "BRAND_PR", "LEGAL_COMPLIANCE", "MANAGER");
                else if ("prediction".equals(action)) access.requireRole(principal, "OPINION_ANALYST", "RISK_REVIEWER", "MANAGER");
                else access.requireRole(principal, "OPINION_ANALYST", "MANAGER");
            }
        }
        if (parts.length >= 5 && "work-orders".equals(parts[3])) {
            access.requireWorkOrderRead(principal, parts[4]);
            if (!"GET".equals(method)) {
                String action = parts.length >= 6 ? parts[5] : "";
                if ("cancellation-requests".equals(action) || "cancellations".equals(action)) {
                    access.requireRole(principal, "OPINION_ANALYST", "RISK_REVIEWER", "BUSINESS_HANDLER", "CONSUMER_PROTECTION", "BRAND_PR", "LEGAL_COMPLIANCE", "MANAGER");
                } else {
                    access.requireRole(principal, "BUSINESS_HANDLER", "CONSUMER_PROTECTION", "BRAND_PR", "LEGAL_COMPLIANCE", "MANAGER");
                }
            }
        }
    }

    private static final class AuthenticatedRequest extends HttpServletRequestWrapper {
        private final String operator;
        private AuthenticatedRequest(HttpServletRequest request, String operator) { super(request); this.operator = operator; }
        @Override public String getHeader(String name) { return "X-Demo-Operator".equalsIgnoreCase(name) ? operator : super.getHeader(name); }
    }
}
