package com.medicine.modules.admin.controller;

import com.medicine.common.RequireRole;
import com.medicine.common.Result;
import com.medicine.modules.admin.service.AdminDashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 店长模块控制器：工作台经营大盘概览
 */
@RestController
@RequestMapping("/api/dashboard")
@RequireRole({"ADMIN"})
public class AdminDashboardController {

    private final AdminDashboardService dashboardService;

    public AdminDashboardController(AdminDashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/summary")
    public Result<Map<String, Object>> summary() {
        return Result.success(dashboardService.buildSummary());
    }
}
