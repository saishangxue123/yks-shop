package com.yks.shop.auth;

import com.yks.shop.common.api.ApiResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
}
