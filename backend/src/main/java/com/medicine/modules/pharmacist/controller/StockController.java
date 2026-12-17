package com.medicine.modules.pharmacist.controller;

import com.medicine.common.RequireRole;
import com.medicine.common.Result;
import com.medicine.modules.pharmacist.service.StockService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 药师模块控制器：库存批次与盘点预警
 */
@RestController
@RequestMapping("/api/stock")
public class StockController {

    private final StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    @GetMapping("/batches")
    @RequireRole({"ADMIN", "PHARMACIST", "CASHIER"})
    public Result<List<Map<String, Object>>> batches(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int onlyAvailable) {
        return Result.success(stockService.listBatches(keyword, onlyAvailable));
    }

    @PostMapping("/adjust")
    @RequireRole({"PHARMACIST"})
    public Result<Void> adjust(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        Long operatorId = (Long) request.getAttribute("userId");
        if (body == null || body.get("batchId") == null || body.get("quantity") == null) {
            throw new com.medicine.common.BusinessException("批次ID与调整数量不能为空");
        }
        Long batchId = Long.valueOf(body.get("batchId").toString());
        int newQuantity = Integer.parseInt(body.get("quantity").toString());
        stockService.adjustBatchQuantity(batchId, newQuantity, operatorId);
        return Result.success("库存盘点调整成功", null);
    }
}
