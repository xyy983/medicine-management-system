package com.medicine.modules.cashier.controller;

import com.medicine.common.RequireRole;
import com.medicine.common.Result;
import com.medicine.modules.pharmacist.entity.MedInfo;
import com.medicine.modules.pharmacist.service.MedicineService;
import com.medicine.shared.task.service.AlertTaskService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 收银模块控制器：前台一线药品缺货/售罄上报
 */
@RestController
@RequestMapping("/api/tasks")
public class CashierShortageController {

    private final MedicineService medicineService;
    private final AlertTaskService alertTaskService;

    public CashierShortageController(MedicineService medicineService, AlertTaskService alertTaskService) {
        this.medicineService = medicineService;
        this.alertTaskService = alertTaskService;
    }

    @PostMapping("/shortage")
    @RequireRole({"CASHIER"})
    public Result<Void> reportShortage(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        Long userId = (Long) request.getAttribute("userId");
        Long medicineId = body != null && body.get("medicineId") != null ? Long.valueOf(body.get("medicineId").toString()) : null;
        MedInfo med = medicineService.getMedicineOrThrow(medicineId);
        if (!Integer.valueOf(1).equals(med.getStatus())) {
            throw new com.medicine.common.BusinessException("该药品已停售，无需上报缺货");
        }
        Integer suggestQty = med.getMinStock() != null && med.getMinStock() > 0 ? med.getMinStock() : 20;
        String remark = body != null && body.get("remark") != null ? body.get("remark").toString().trim() : "";

        alertTaskService.createShortageReportTask(medicineId, suggestQty, remark, userId);
        return Result.success("缺货信息已上报至药师与店长", null);
    }
}
