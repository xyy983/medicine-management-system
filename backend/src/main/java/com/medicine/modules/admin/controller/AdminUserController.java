package com.medicine.modules.admin.controller;

import com.medicine.auth.entity.SysUser;
import com.medicine.common.RequireRole;
import com.medicine.common.Result;
import com.medicine.modules.admin.service.AdminUserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 店长模块控制器：员工账号招录、离职与权限管理
 */
@RestController
@RequestMapping("/api/users")
@RequireRole({"ADMIN"})
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    public Result<List<SysUser>> list() {
        return Result.success(adminUserService.listUsers());
    }

    @PostMapping
    public Result<Void> save(HttpServletRequest request, @RequestBody SysUser user) {
        Long currentUserId = (Long) request.getAttribute("userId");
        adminUserService.saveUser(currentUserId, user);
        return Result.success("保存成功", null);
    }

    @PostMapping("/{id}/reset-password")
    public Result<Void> resetPassword(@PathVariable Long id) {
        adminUserService.resetPassword(id);
        return Result.success("已重置密码为 123456", null);
    }
}
