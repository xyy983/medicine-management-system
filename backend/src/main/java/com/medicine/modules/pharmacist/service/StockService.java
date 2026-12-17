package com.medicine.modules.pharmacist.service;

import com.medicine.common.BusinessException;
import com.medicine.modules.pharmacist.entity.MedInfo;
import com.medicine.modules.pharmacist.entity.MedStockBatch;
import com.medicine.modules.pharmacist.mapper.MedInfoMapper;
import com.medicine.modules.pharmacist.mapper.MedStockBatchMapper;
import com.medicine.shared.event.StockZeroedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 药师模块服务层：库存批次查询、盘点、禁售锁定与对外扣减契约
 */
@Service
public class StockService {

    /**
     * 窄返回契约：供收银模块完成扣库存后生成销售明细，避免跨模块直接访问库存表
     */
    public record SaleDeductionResult(Long medicineId, Long batchId, String batchNo,
                                      BigDecimal retailPrice, boolean isPrescription) {
    }

    private final MedStockBatchMapper batchMapper;
    private final MedInfoMapper medInfoMapper;
    private final ApplicationEventPublisher eventPublisher;

    public StockService(MedStockBatchMapper batchMapper,
                        MedInfoMapper medInfoMapper,
                        ApplicationEventPublisher eventPublisher) {
        this.batchMapper = batchMapper;
        this.medInfoMapper = medInfoMapper;
        this.eventPublisher = eventPublisher;
    }

    public List<Map<String, Object>> listBatches(String keyword, int onlyAvailable) {
        return batchMapper.selectBatchDetails(keyword, onlyAvailable);
    }

    /**
     * 药师盘点/报损调整（数量清零时发布 StockZeroedEvent，解耦自动关闭下架任务）
     */
    @Transactional(rollbackFor = Exception.class)
    public void adjustBatchQuantity(Long batchId, int newQuantity, Long operatorId) {
        if (batchId == null) {
            throw new BusinessException("请选择需要盘点的库存批次");
        }
        if (newQuantity < 0) {
            throw new BusinessException("调整后的库存数量不能小于 0");
        }
        MedStockBatch batch = batchMapper.selectById(batchId);
        if (batch == null) {
            throw new BusinessException("库存批次不存在");
        }
        int currentQty = batch.getQuantity() != null ? batch.getQuantity() : 0;
        if (Integer.valueOf(1).equals(batch.getSaleLocked()) && newQuantity > currentQty) {
            throw new BusinessException("已禁售锁定批次仅允许核减或清零，不可调增库存");
        }
        batch.setQuantity(newQuantity);
        batchMapper.updateById(batch);

        if (newQuantity == 0) {
            eventPublisher.publishEvent(new StockZeroedEvent(batchId, operatorId, "盘点清零完成"));
        }
    }

    /**
     * 供店长模块调用：立即锁定问题批次禁止收银售卖
     */
    @Transactional(rollbackFor = Exception.class)
    public MedStockBatch lockBatchForRemoval(Long batchId) {
        if (batchId == null) {
            throw new BusinessException("请选择需要下架的库存批次");
        }
        MedStockBatch batch = batchMapper.selectById(batchId);
        if (batch == null) {
            throw new BusinessException("库存批次不存在");
        }
        if (!Integer.valueOf(1).equals(batch.getSaleLocked())) {
            batch.setSaleLocked(1);
            batchMapper.updateById(batch);
        }
        return batch;
    }

    /**
     * 药师执行下架任务一键清零并保持禁售锁定，发布清零事件闭环任务
     */
    @Transactional(rollbackFor = Exception.class)
    public void zeroBatchForRemoval(Long batchId, Long operatorId, String handleNote) {
        MedStockBatch batch = batchMapper.selectById(batchId);
        if (batch != null) {
            batch.setQuantity(0);
            batch.setSaleLocked(1);
            batchMapper.updateById(batch);
        }
        eventPublisher.publishEvent(new StockZeroedEvent(batchId, operatorId, handleNote));
    }

    /**
     * 供收银模块调用：执行禁售/过期/停售/余量四重校验并原子扣减批次库存（防并发超卖）
     */
    @Transactional(rollbackFor = Exception.class)
    public SaleDeductionResult deductBatchForSale(Long batchId, int quantity) {
        if (batchId == null || quantity <= 0) {
            throw new BusinessException("销售批次或数量参数不合法");
        }
        MedStockBatch batch = batchMapper.selectById(batchId);
        if (batch == null) {
            throw new BusinessException("所选库存批次不存在");
        }
        if (Integer.valueOf(1).equals(batch.getSaleLocked())) {
            throw new BusinessException("批号 " + batch.getBatchNo() + " 已被店长指令下架禁售，无法出库！");
        }
        if (batch.getExpireDate().isBefore(LocalDate.now())) {
            throw new BusinessException("批号 " + batch.getBatchNo() + " 已过期，禁止销售！");
        }
        if (batch.getQuantity() == null || batch.getQuantity() < quantity) {
            throw new BusinessException("批号 " + batch.getBatchNo() + " 库存不足（当前余量：" + (batch.getQuantity() == null ? 0 : batch.getQuantity()) + "）");
        }
        MedInfo med = medInfoMapper.selectById(batch.getMedicineId());
        if (med == null || !Integer.valueOf(1).equals(med.getStatus())) {
            throw new BusinessException("该药品已停售或不存在，禁止出库！");
        }

        int updated = batchMapper.deductQuantityAtomically(batchId, quantity);
        if (updated == 0) {
            // 并发场景下被其他收银台抢扣或刚被店长禁售，重查最新状态给出准确提示
            MedStockBatch latest = batchMapper.selectById(batchId);
            if (latest == null) {
                throw new BusinessException("所选库存批次不存在");
            }
            if (Integer.valueOf(1).equals(latest.getSaleLocked())) {
                throw new BusinessException("批号 " + latest.getBatchNo() + " 已被店长指令下架禁售，无法出库！");
            }
            if (latest.getExpireDate().isBefore(LocalDate.now())) {
                throw new BusinessException("批号 " + latest.getBatchNo() + " 已过期，禁止销售！");
            }
            throw new BusinessException("批号 " + latest.getBatchNo() + " 库存不足（当前余量：" + (latest.getQuantity() == null ? 0 : latest.getQuantity()) + "）");
        }

        boolean isRx = Integer.valueOf(1).equals(med.getIsPrescription());
        return new SaleDeductionResult(med.getId(), batch.getId(), batch.getBatchNo(), med.getRetailPrice(), isRx);
    }
}
