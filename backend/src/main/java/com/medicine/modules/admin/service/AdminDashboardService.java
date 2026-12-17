package com.medicine.modules.admin.service;

import com.medicine.modules.cashier.service.OutboundService;
import com.medicine.modules.pharmacist.entity.MedInfo;
import com.medicine.modules.pharmacist.service.MedicineService;
import com.medicine.modules.pharmacist.service.StockService;
import com.medicine.shared.task.service.AlertTaskService;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 店长模块服务层：工作台经营大盘聚合（通过各模块窄 Service 接口汇总，不直接访问任何 Mapper）
 */
@Service
public class AdminDashboardService {

    private final MedicineService medicineService;
    private final StockService stockService;
    private final OutboundService outboundService;
    private final AdminUserService adminUserService;
    private final AlertTaskService alertTaskService;

    public AdminDashboardService(MedicineService medicineService,
                                 StockService stockService,
                                 OutboundService outboundService,
                                 AdminUserService adminUserService,
                                 AlertTaskService alertTaskService) {
        this.medicineService = medicineService;
        this.stockService = stockService;
        this.outboundService = outboundService;
        this.adminUserService = adminUserService;
        this.alertTaskService = alertTaskService;
    }

    public Map<String, Object> buildSummary() {
        List<MedInfo> allMedicines = medicineService.listMedicinesWithStock(null, null);
        // 经营大盘仅统计在售药品，避免停售药品计入在售总数或持续触发低库存预警
        List<MedInfo> activeMedicines = allMedicines.stream()
                .filter(m -> Integer.valueOf(1).equals(m.getStatus()))
                .toList();
        List<Map<String, Object>> batches = stockService.listBatches(null, 0);

        int totalStockUnits = activeMedicines.stream()
                .mapToInt(m -> m.getTotalStock() != null ? m.getTotalStock() : 0)
                .sum();

        List<MedInfo> lowStockList = activeMedicines.stream()
                .filter(m -> (m.getTotalStock() != null ? m.getTotalStock() : 0) < (m.getMinStock() != null ? m.getMinStock() : 0))
                .toList();

        List<Map<String, Object>> nearExpiryList = batches.stream()
                .filter(b -> {
                    int qty = ((Number) b.get("quantity")).intValue();
                    long days = ((Number) b.get("remainDays")).longValue();
                    return qty > 0 && days >= 0 && days <= 90;
                })
                .toList();

        List<Map<String, Object>> expiredList = batches.stream()
                .filter(b -> {
                    int qty = ((Number) b.get("quantity")).intValue();
                    long days = ((Number) b.get("remainDays")).longValue();
                    return qty > 0 && days < 0;
                })
                .toList();

        List<Map<String, Object>> alertTasks = alertTaskService.listTasks(null, null);
        long pendingTaskCount = alertTasks.stream().filter(t -> "PENDING".equals(t.get("status"))).count();

        Map<String, Object> data = new HashMap<>();
        data.put("totalMedicines", activeMedicines.size());
        data.put("totalStockUnits", totalStockUnits);
        data.put("lowStockCount", lowStockList.size());
        data.put("nearExpiryCount", nearExpiryList.size());
        data.put("expiredCount", expiredList.size());
        data.put("lowStockList", lowStockList);
        data.put("nearExpiryList", nearExpiryList);
        data.put("expiredList", expiredList);
        data.put("staffStats", adminUserService.getActiveStaffStats());
        data.put("pendingTaskCount", pendingTaskCount);
        data.put("alertTasks", alertTasks);
        data.putAll(outboundService.getSalesDashboardSummary());
        return data;
    }
}
