package com.medicine.modules.pharmacist.controller;

import com.medicine.common.RequireRole;
import com.medicine.common.Result;
import com.medicine.modules.pharmacist.dto.InboundCreateRequest;
import com.medicine.modules.pharmacist.service.InboundService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 药师模块控制器：采购入库管理
 */
@RestController
@RequestMapping("/api/inbound")
@RequireRole({"PHARMACIST"})
public class InboundController {

    private final InboundService inboundService;

    public InboundController(InboundService inboundService) {
        this.inboundService = inboundService;
    }

    @GetMapping
    public Result<List<Map<String, Object>>> list() {
        return Result.success(inboundService.listOrders());
    }

    @GetMapping("/{id}/items")
    public Result<List<Map<String, Object>>> items(@PathVariable Long id) {
        return Result.success(inboundService.listOrderItems(id));
    }

    @PostMapping
    public Result<String> create(HttpServletRequest request, @Valid @RequestBody InboundCreateRequest req) {
        Long operatorId = (Long) request.getAttribute("userId");
        String orderNo = inboundService.createInbound(operatorId, req);
        return Result.success("采购入库成功", orderNo);
    }
}
