package com.medicine.auth.controller;

import com.medicine.auth.dto.LoginRequest;
import com.medicine.auth.dto.PasswordChangeRequest;
import com.medicine.auth.service.AuthService;
import com.medicine.common.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 控制器：公共认证模块（登录、在职快捷账号、个人改密）
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/active-accounts")
    public Result<List<Map<String, Object>>> activeAccounts() {
        return Result.success(authService.listActiveAccounts());
    }

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginRequest req) {
        return Result.success("登录成功", authService.login(req));
    }

    @GetMapping("/info")
    public Result<Map<String, Object>> info(HttpServletRequest request) {
        Long userId = (Long) request.getAttribute("userId");
        return Result.success(authService.getUserInfo(userId));
    }

    @PostMapping("/password")
    public Result<Void> changePassword(HttpServletRequest request, @Valid @RequestBody PasswordChangeRequest req) {
        Long userId = (Long) request.getAttribute("userId");
        authService.changePassword(userId, req);
        return Result.success("密码修改成功", null);
    }
}
