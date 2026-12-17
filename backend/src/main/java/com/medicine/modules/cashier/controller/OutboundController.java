package com.medicine.modules.cashier.controller;

import com.medicine.common.RequireRole;
import com.medicine.common.Result;
import com.medicine.modules.cashier.dto.OutboundCreateRequest;
import com.medicine.modules.cashier.service.OutboundService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 收银模块控制器：前台零售收银出库与销售流水查询
 */
@RestController
@RequestMapping("/api/outbound")
@RequireRole({"CASHIER"})
public class OutboundController {

    private final OutboundService outboundService;

    public OutboundController(OutboundService outboundService) {
        this.outboundService = outboundService;
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list() {
        return Result.success(outboundService.listOrders());
    }

    @GetMapping("/{id}/items")
    public Result<List<Map<String, Object>>> items(@PathVariable Long id) {
        return Result.success(outboundService.listOrderItems(id));
    }

    @PostMapping
    public Result<String> create(HttpServletRequest request, @Valid @RequestBody OutboundCreateRequest req) {
        Long operatorId = (Long) request.getAttribute("userId");
        String orderNo = outboundService.createSaleOrder(operatorId, req);
        return Result.success("销售出库成功", orderNo);
    }
}
