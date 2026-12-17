package com.medicine.modules.pharmacist.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medicine.common.BusinessException;
import com.medicine.modules.pharmacist.dto.InboundCreateRequest;
import com.medicine.modules.pharmacist.entity.MedInbound;
import com.medicine.modules.pharmacist.entity.MedInboundItem;
import com.medicine.modules.pharmacist.entity.MedInfo;
import com.medicine.modules.pharmacist.entity.MedStockBatch;
import com.medicine.modules.pharmacist.entity.MedSupplier;
import com.medicine.modules.pharmacist.mapper.MedInboundItemMapper;
import com.medicine.modules.pharmacist.mapper.MedInboundMapper;
import com.medicine.modules.pharmacist.mapper.MedInfoMapper;
import com.medicine.modules.pharmacist.mapper.MedStockBatchMapper;
import com.medicine.modules.pharmacist.mapper.MedSupplierMapper;
import com.medicine.shared.event.InboundCompletedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 药师模块服务层：采购入库单管理（完成后发布 InboundCompletedEvent 解耦闭环任务）
 */
@Service
public class InboundService {

    private final MedInboundMapper inboundMapper;
    private final MedInboundItemMapper inboundItemMapper;
    private final MedStockBatchMapper batchMapper;
    private final MedSupplierMapper supplierMapper;
    private final MedInfoMapper medInfoMapper;
    private final ApplicationEventPublisher eventPublisher;

    public InboundService(MedInboundMapper inboundMapper,
                          MedInboundItemMapper inboundItemMapper,
                          MedStockBatchMapper batchMapper,
                          MedSupplierMapper supplierMapper,
                          MedInfoMapper medInfoMapper,
                          ApplicationEventPublisher eventPublisher) {
        this.inboundMapper = inboundMapper;
        this.inboundItemMapper = inboundItemMapper;
        this.batchMapper = batchMapper;
        this.supplierMapper = supplierMapper;
        this.medInfoMapper = medInfoMapper;
        this.eventPublisher = eventPublisher;
    }

    public List<Map<String, Object>> listOrders() {
        return inboundMapper.selectInboundList();
    }

    public List<Map<String, Object>> listOrderItems(Long inboundId) {
        return inboundItemMapper.selectItemsByInboundId(inboundId);
    }

    @Transactional(rollbackFor = Exception.class)
    public String createInbound(Long operatorId, InboundCreateRequest req) {
        MedSupplier supplier = supplierMapper.selectById(req.getSupplierId());
        if (supplier == null || !Integer.valueOf(1).equals(supplier.getStatus())) {
            throw new BusinessException("所选供应商不存在或已停用，无法办理采购入库");
        }

        LocalDate today = LocalDate.now();
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (InboundCreateRequest.Item item : req.getItems()) {
            String batchNo = item.getBatchNo() != null ? item.getBatchNo().trim() : "";
            if (batchNo.isEmpty()) {
                throw new BusinessException("生产批号不能为空");
            }
            item.setBatchNo(batchNo);

            MedInfo med = medInfoMapper.selectById(item.getMedicineId());
            if (med == null || !Integer.valueOf(1).equals(med.getStatus())) {
                throw new BusinessException("明细中包含不存在或已停售的药品，无法入库");
            }
            if (item.getUnitPrice() == null || item.getUnitPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new BusinessException("进货单价不能为负数（批号：" + batchNo + "）");
            }
            if (item.getExpireDate().isBefore(item.getManufactureDate())) {
                throw new BusinessException("有效期不能早于生产日期（批号：" + batchNo + "）");
            }
            if (item.getExpireDate().isBefore(today)) {
                throw new BusinessException("批号 " + batchNo + " 已过有效期，禁止采购入库");
            }
            totalAmount = totalAmount.add(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }

        String orderNo = "IN" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + ThreadLocalRandom.current().nextInt(10, 99);

        MedInbound inbound = new MedInbound();
        inbound.setOrderNo(orderNo);
        inbound.setSupplierId(req.getSupplierId());
        inbound.setOperatorId(operatorId);
        inbound.setTotalAmount(totalAmount);
        inbound.setRemark(req.getRemark());
        inboundMapper.insert(inbound);

        Set<Long> inboundMedicineIds = new HashSet<>();
        for (InboundCreateRequest.Item item : req.getItems()) {
            BigDecimal sub = item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity()));

            MedInboundItem detail = new MedInboundItem();
            detail.setInboundId(inbound.getId());
            detail.setMedicineId(item.getMedicineId());
            detail.setBatchNo(item.getBatchNo());
            detail.setManufactureDate(item.getManufactureDate());
            detail.setExpireDate(item.getExpireDate());
            detail.setQuantity(item.getQuantity());
            detail.setUnitPrice(item.getUnitPrice());
            detail.setSubtotal(sub);
            inboundItemMapper.insert(detail);

            MedStockBatch batch = batchMapper.selectOne(new LambdaQueryWrapper<MedStockBatch>()
                    .eq(MedStockBatch::getMedicineId, item.getMedicineId())
                    .eq(MedStockBatch::getBatchNo, item.getBatchNo()));
            if (batch == null) {
                batch = new MedStockBatch();
                batch.setMedicineId(item.getMedicineId());
                batch.setBatchNo(item.getBatchNo());
                batch.setSupplierId(req.getSupplierId());
                batch.setManufactureDate(item.getManufactureDate());
                batch.setExpireDate(item.getExpireDate());
                batch.setPurchasePrice(item.getUnitPrice());
                batch.setQuantity(item.getQuantity());
                batch.setSaleLocked(0);
                batchMapper.insert(batch);
            } else {
                if (Integer.valueOf(1).equals(batch.getSaleLocked())) {
                    throw new BusinessException("批号 " + item.getBatchNo() + " 已被禁售锁定，禁止混入新采购药品，请使用新批号入库");
                }
                if (!item.getManufactureDate().equals(batch.getManufactureDate())
                        || !item.getExpireDate().equals(batch.getExpireDate())) {
                    throw new BusinessException("批号 " + item.getBatchNo() + " 已存在但生产日期/有效期不一致，请核对或使用新批号");
                }
                batch.setQuantity(batch.getQuantity() + item.getQuantity());
                batch.setSupplierId(req.getSupplierId());
                batch.setPurchasePrice(item.getUnitPrice());
                batchMapper.updateById(batch);
            }
            inboundMedicineIds.add(item.getMedicineId());
        }

        // 发布领域事件，解耦通知协作任务模块自动闭环对应补货/报缺任务
        eventPublisher.publishEvent(new InboundCompletedEvent(inboundMedicineIds, orderNo, operatorId));
        return orderNo;
    }
}
