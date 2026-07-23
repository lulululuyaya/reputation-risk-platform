package com.sunflower.reputationrisk.auth;

import com.sunflower.reputationrisk.opinion.api.ApiErrorResponse;
import com.sunflower.reputationrisk.opinion.api.ApiSuccessResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@Profile("local")
@RequestMapping("/api/v1")
public class LocalAuthController {
    private final LocalAuthService auth;
    public LocalAuthController(LocalAuthService auth) { this.auth = auth; }

    @PostMapping("/auth/login")
    public ApiSuccessResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LocalAuthService.LoginResult result = auth.login(request.loginName(), request.password());
        return ApiSuccessResponse.ok(new LoginResponse(result.accessToken(), "Bearer", result.expiresAt(), result.user()));
    }

    @GetMapping("/auth/demo-accounts")
    public ApiSuccessResponse<List<LocalAuthService.DemoAccountResponse>> demoAccounts() { return ApiSuccessResponse.ok(auth.demoAccounts()); }

    @GetMapping("/me")
    public ApiSuccessResponse<LocalAuthService.CurrentUserResponse> me(HttpServletRequest request) {
        return ApiSuccessResponse.ok(auth.currentUser(LocalAuthContext.current(request)));
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(LocalAuthService.AuthenticationException.class)
    public ResponseEntity<ApiErrorResponse> unauthenticated() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiErrorResponse.of("AUTHENTICATION_REQUIRED", "用户名或密码错误。", List.of()));
    }

    public record LoginRequest(@NotBlank String loginName, @NotBlank String password) { }
    public record LoginResponse(String accessToken, String tokenType, String expiresAt, LocalAuthService.CurrentUserResponse user) { }
}
