package com.yks.shop.auth;

import com.yks.shop.common.api.ApiResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/api/auth/login")
    public ApiResult<AuthService.LoginResult> login(@Valid @RequestBody LoginRequest request) {
        return ApiResult.ok(authService.login(request.username(), request.password(), request.portal()));
    }

    @PostMapping("/api/auth/sms/send")
    public ApiResult<AuthService.SmsSendResult> sendSms(@Valid @RequestBody SmsSendRequest request) {
        return ApiResult.ok(authService.sendSms(request.phone()));
    }

    @PostMapping("/api/auth/sms/login")
    public ApiResult<AuthService.LoginResult> loginBySms(@Valid @RequestBody SmsLoginRequest request) {
        return ApiResult.ok(authService.loginBySms(request.phone(), request.code()));
    }

    @PostMapping("/api/auth/refresh")
    public ApiResult<AuthService.LoginResult> refresh(@Valid @RequestBody RefreshRequest request) {
        return ApiResult.ok(authService.refresh(request.refreshToken(), request.portal()));
    }

    @PostMapping("/api/auth/logout")
    public ApiResult<Void> logout(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            authService.logout(header.substring(7).trim());
        }
        return ApiResult.ok(null);
    }

    @GetMapping("/api/auth/me")
    @RequireLogin
    public ApiResult<AuthService.UserView> me() {
        return ApiResult.ok(AuthService.UserView.from(AuthContext.get()));
    }

    @GetMapping("/api/health")
    public ApiResult<String> health() {
        return ApiResult.ok("ok");
    }

    public record LoginRequest(
            @NotBlank(message = "请填写账号") String username,
            @NotBlank(message = "请填写密码") String password,
            @NotBlank(message = "缺少登录入口") String portal
    ) {
    }

    public record SmsSendRequest(
            @NotBlank(message = "请填写手机号")
            @Pattern(regexp = "^1[3-9]\\d{9}$", message = "请填写正确的手机号") String phone
    ) {
    }

    public record SmsLoginRequest(
            @NotBlank(message = "请填写手机号")
            @Pattern(regexp = "^1[3-9]\\d{9}$", message = "请填写正确的手机号") String phone,
            @NotBlank(message = "请填写验证码")
            @Pattern(regexp = "^\\d{6}$", message = "请填写 6 位验证码") String code
    ) {
    }

    public record RefreshRequest(
            @NotBlank(message = "登录已过期，请重新登录") String refreshToken,
            @NotBlank(message = "缺少登录入口") String portal
    ) {
    }
}
