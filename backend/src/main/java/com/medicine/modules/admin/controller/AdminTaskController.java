package com.medicine.modules.admin.controller;

import com.medicine.common.RequireRole;
import com.medicine.common.Result;
import com.medicine.modules.admin.service.AdminTaskService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 店长模块控制器：预警督办派单（补货指令 / 禁售下架指令）
 */
@RestController
@RequestMapping("/api/tasks")
public class AdminTaskController {

    private final AdminTaskService adminTaskService;

    public AdminTaskController(AdminTaskService adminTaskService) {
        this.adminTaskService = adminTaskService;
    }

    @PostMapping("/restock")
    @RequireRole({"ADMIN"})
    public Result<Void> createRestock(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        Long adminId = (Long) request.getAttribute("userId");
        Long medicineId = body != null && body.get("medicineId") != null ? Long.valueOf(body.get("medicineId").toString()) : null;
        Integer suggestQty = body != null && body.get("suggestQty") != null ? Integer.valueOf(body.get("suggestQty").toString()) : 30;
        String remark = body != null && body.get("remark") != null ? body.get("remark").toString().trim() : "";

        String msg = adminTaskService.dispatchRestock(medicineId, suggestQty, remark, adminId);
        return Result.success(msg, null);
    }

    @PostMapping("/remove-batch")
    @RequireRole({"ADMIN"})
    public Result<Void> createRemoveBatch(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        Long adminId = (Long) request.getAttribute("userId");
        Long batchId = body != null && body.get("batchId") != null ? Long.valueOf(body.get("batchId").toString()) : null;
        String remark = body != null && body.get("remark") != null ? body.get("remark").toString().trim() : "";

        String msg = adminTaskService.dispatchRemoveBatch(batchId, remark, adminId);
        return Result.success(msg, null);
    }
}
