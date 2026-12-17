package com.medicine.modules.admin.service;

import com.medicine.common.BusinessException;
import com.medicine.modules.pharmacist.entity.MedStockBatch;
import com.medicine.modules.pharmacist.service.MedicineService;
import com.medicine.modules.pharmacist.service.StockService;
import com.medicine.shared.task.service.AlertTaskService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 店长模块服务层：督办派单编排（补货指令 & 禁售下架指令）
 */
@Service
public class AdminTaskService {

    private final MedicineService medicineService;
    private final StockService stockService;
    private final AlertTaskService alertTaskService;

    public AdminTaskService(MedicineService medicineService,
                            StockService stockService,
                            AlertTaskService alertTaskService) {
        this.medicineService = medicineService;
        this.stockService = stockService;
        this.alertTaskService = alertTaskService;
    }

    public String dispatchRestock(Long medicineId, Integer suggestQty, String remark, Long adminId) {
        var med = medicineService.getMedicineOrThrow(medicineId);
        if (!Integer.valueOf(1).equals(med.getStatus())) {
            throw new BusinessException("该药品已停售，无法派发补货指令");
        }
        int qty = suggestQty != null ? suggestQty : 30;
        if (qty <= 0) {
            throw new BusinessException("建议补货数量必须大于 0");
        }
        return alertTaskService.createOrUpgradeRestockTask(medicineId, qty, remark, adminId);
    }

    @Transactional(rollbackFor = Exception.class)
    public String dispatchRemoveBatch(Long batchId, String remark, Long adminId) {
        MedStockBatch batch = stockService.lockBatchForRemoval(batchId);
        if (batch.getQuantity() == null || batch.getQuantity() <= 0) {
            return "该批次已禁售锁定（当前库存已为 0）";
        }
        return alertTaskService.createOrUpdateRemoveBatchTask(batch.getMedicineId(), batch.getId(), remark, adminId);
    }
}
