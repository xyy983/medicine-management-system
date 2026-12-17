package com.medicine.modules.pharmacist.controller;

import com.medicine.common.BusinessException;
import com.medicine.common.RequireRole;
import com.medicine.common.Result;
import com.medicine.modules.pharmacist.service.StockService;
import com.medicine.shared.task.entity.MedAlertTask;
import com.medicine.shared.task.service.AlertTaskService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 药师模块控制器：药师岗位待办池查询与下架清零执行
 */
@RestController
@RequestMapping("/api/tasks")
public class PharmacistTaskController {

    private final AlertTaskService alertTaskService;
    private final StockService stockService;

    public PharmacistTaskController(AlertTaskService alertTaskService, StockService stockService) {
        this.alertTaskService = alertTaskService;
        this.stockService = stockService;
    }

    @GetMapping
    @RequireRole({"ADMIN", "PHARMACIST"})
    public Result<List<Map<String, Object>>> list(HttpServletRequest request,
                                                  @RequestParam(required = false) String status) {
        String role = (String) request.getAttribute("role");
        String targetRole = "PHARMACIST".equals(role) ? "PHARMACIST" : null;
        return Result.success(alertTaskService.listTasks(status, targetRole));
    }

    @GetMapping("/pending-count")
    @RequireRole({"ADMIN", "PHARMACIST"})
    public Result<Long> pendingCount(HttpServletRequest request) {
        String role = (String) request.getAttribute("role");
        String targetRole = "PHARMACIST".equals(role) ? "PHARMACIST" : null;
        return Result.success(alertTaskService.countPending(targetRole));
    }

    @PostMapping("/{id}/complete-remove")
    @RequireRole({"PHARMACIST"})
    public Result<Void> completeRemove(HttpServletRequest request,
                                       @PathVariable Long id,
                                       @RequestBody(required = false) Map<String, Object> body) {
        Long operatorId = (Long) request.getAttribute("userId");
        MedAlertTask task = alertTaskService.getByIdOrThrow(id);
        if ("DONE".equals(task.getStatus())) {
            return Result.success("该任务已完成", null);
        }
        if (!"REMOVE_BATCH".equals(task.getTaskType()) || task.getBatchId() == null) {
            throw new BusinessException("仅下架任务支持一键清零闭环");
        }
        String note = body != null && body.get("handleNote") != null ? body.get("handleNote").toString().trim() : "";
        String finalNote = StringUtils.hasText(note) ? note : "已核对下架并报损清零";
        stockService.zeroBatchForRemoval(task.getBatchId(), operatorId, finalNote);
        return Result.success("批次库存已清零，下架任务已完成", null);
    }
}
