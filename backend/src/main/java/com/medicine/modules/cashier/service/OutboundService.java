package com.medicine.modules.cashier.service;

import com.medicine.common.BusinessException;
import com.medicine.modules.cashier.dto.OutboundCreateRequest;
import com.medicine.modules.cashier.entity.MedOutbound;
import com.medicine.modules.cashier.entity.MedOutboundItem;
import com.medicine.modules.cashier.mapper.MedOutboundItemMapper;
import com.medicine.modules.cashier.mapper.MedOutboundMapper;
import com.medicine.modules.pharmacist.service.StockService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 收银模块服务层：零售开单出库与销售统计汇总（通过 StockService 扣减库存，不直接访问库存表）
 */
@Service
public class OutboundService {

    private final MedOutboundMapper outboundMapper;
    private final MedOutboundItemMapper outboundItemMapper;
    private final StockService stockService;

    public OutboundService(MedOutboundMapper outboundMapper,
                           MedOutboundItemMapper outboundItemMapper,
                           StockService stockService) {
        this.outboundMapper = outboundMapper;
        this.outboundItemMapper = outboundItemMapper;
        this.stockService = stockService;
    }

    public List<Map<String, Object>> listOrders() {
        return outboundMapper.selectOutboundList();
    }

    public List<Map<String, Object>> listOrderItems(Long outboundId) {
        return outboundItemMapper.selectItemsByOutboundId(outboundId);
    }

    @Transactional(rollbackFor = Exception.class)
    public String createSaleOrder(Long operatorId, OutboundCreateRequest req) {
        // 合并同一订单中重复传入的相同批次，避免产生重复明细行
        Map<Long, Integer> mergedQuantities = new LinkedHashMap<>();
        for (OutboundCreateRequest.Item item : req.getItems()) {
            mergedQuantities.merge(item.getBatchId(), item.getQuantity(), Integer::sum);
        }

        String prescriptionNote = req.getPrescriptionNote() != null ? req.getPrescriptionNote().trim() : "";

        MedOutbound outbound = new MedOutbound();
        String orderNo = "OUT" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + ThreadLocalRandom.current().nextInt(10, 99);
        outbound.setOrderNo(orderNo);
        outbound.setOperatorId(operatorId);
        outbound.setCustomerName(StringUtils.hasText(req.getCustomerName()) ? req.getCustomerName().trim() : "零售顾客");
        outbound.setPrescriptionNote(prescriptionNote);
        outbound.setTotalAmount(BigDecimal.ZERO);
        outboundMapper.insert(outbound);

        BigDecimal totalAmount = BigDecimal.ZERO;
        boolean containsPrescription = false;
        for (Map.Entry<Long, Integer> entry : mergedQuantities.entrySet()) {
            Long batchId = entry.getKey();
            int qty = entry.getValue();

            // 跨模块调用药师模块库存服务进行禁售/效期/余量原子校验并扣减库存
            StockService.SaleDeductionResult deducted = stockService.deductBatchForSale(batchId, qty);
            if (deducted.isPrescription()) {
                containsPrescription = true;
            }
            BigDecimal sub = deducted.retailPrice().multiply(BigDecimal.valueOf(qty));
            totalAmount = totalAmount.add(sub);

            MedOutboundItem detail = new MedOutboundItem();
            detail.setOutboundId(outbound.getId());
            detail.setMedicineId(deducted.medicineId());
            detail.setBatchId(deducted.batchId());
            detail.setBatchNo(deducted.batchNo());
            detail.setQuantity(qty);
            detail.setUnitPrice(deducted.retailPrice());
            detail.setSubtotal(sub);
            outboundItemMapper.insert(detail);
        }

        if (containsPrescription && !StringUtils.hasText(prescriptionNote)) {
            throw new BusinessException("订单包含处方药(Rx)，请先在【处方备注】中登记处方信息");
        }

        outbound.setTotalAmount(totalAmount);
        outboundMapper.updateById(outbound);
        return orderNo;
    }

    /**
     * 供店长工作台只读调用：汇总今日营收、近期趋势与热销 TOP 5
     */
    public Map<String, Object> getSalesDashboardSummary() {
        BigDecimal todaySales = outboundMapper.selectTodaySalesAmount();
        Integer todayOrders = outboundMapper.selectTodayOrderCount();
        List<Map<String, Object>> salesTrend = outboundMapper.selectLast7DaysTrend();
        if (salesTrend == null || salesTrend.isEmpty()) {
            salesTrend = outboundMapper.selectRecent7SalesDaysTrend();
        }

        Map<String, Object> stats = new HashMap<>();
        stats.put("todaySalesAmount", todaySales != null ? todaySales : BigDecimal.ZERO);
        stats.put("todayOrderCount", todayOrders != null ? todayOrders : 0);
        stats.put("salesTrend", salesTrend);
        stats.put("topMedicines", outboundItemMapper.selectTopSellingMedicines());
        return stats;
    }
}
