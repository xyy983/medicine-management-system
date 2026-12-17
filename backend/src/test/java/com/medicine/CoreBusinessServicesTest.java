package com.medicine;

import com.medicine.auth.entity.SysUser;
import com.medicine.auth.mapper.SysUserMapper;
import com.medicine.common.BusinessException;
import com.medicine.modules.admin.service.AdminUserService;
import com.medicine.modules.cashier.dto.OutboundCreateRequest;
import com.medicine.modules.cashier.entity.MedOutbound;
import com.medicine.modules.cashier.entity.MedOutboundItem;
import com.medicine.modules.cashier.mapper.MedOutboundItemMapper;
import com.medicine.modules.cashier.mapper.MedOutboundMapper;
import com.medicine.modules.cashier.service.OutboundService;
import com.medicine.modules.pharmacist.dto.InboundCreateRequest;
import com.medicine.modules.pharmacist.entity.MedInbound;
import com.medicine.modules.pharmacist.entity.MedInfo;
import com.medicine.modules.pharmacist.entity.MedStockBatch;
import com.medicine.modules.pharmacist.entity.MedSupplier;
import com.medicine.modules.pharmacist.mapper.MedCategoryMapper;
import com.medicine.modules.pharmacist.mapper.MedInboundItemMapper;
import com.medicine.modules.pharmacist.mapper.MedInboundMapper;
import com.medicine.modules.pharmacist.mapper.MedInfoMapper;
import com.medicine.modules.pharmacist.mapper.MedStockBatchMapper;
import com.medicine.modules.pharmacist.mapper.MedSupplierMapper;
import com.medicine.modules.pharmacist.service.InboundService;
import com.medicine.modules.pharmacist.service.MedicineService;
import com.medicine.modules.pharmacist.service.StockService;
import com.medicine.shared.event.InboundCompletedEvent;
import com.medicine.shared.event.StockZeroedEvent;
import com.medicine.shared.task.entity.MedAlertTask;
import com.medicine.shared.task.mapper.MedAlertTaskMapper;
import com.medicine.shared.task.service.AlertTaskService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CoreBusinessServicesTest {

    @Mock private MedStockBatchMapper batchMapper;
    @Mock private MedInfoMapper medInfoMapper;
    @Mock private MedCategoryMapper categoryMapper;
    @Mock private MedSupplierMapper supplierMapper;
    @Mock private MedInboundMapper inboundMapper;
    @Mock private MedInboundItemMapper inboundItemMapper;
    @Mock private MedOutboundMapper outboundMapper;
    @Mock private MedOutboundItemMapper outboundItemMapper;
    @Mock private SysUserMapper sysUserMapper;
    @Mock private MedAlertTaskMapper alertTaskMapper;
    @Mock private ApplicationEventPublisher eventPublisher;

    @Test
    void stockDeduct_atomicSuccessAndConcurrentOversellBlocked() {
        StockService stockService = new StockService(batchMapper, medInfoMapper, eventPublisher);

        MedStockBatch batch = new MedStockBatch();
        batch.setId(10L);
        batch.setMedicineId(1L);
        batch.setBatchNo("B202601");
        batch.setQuantity(5);
        batch.setSaleLocked(0);
        batch.setExpireDate(LocalDate.now().plusMonths(6));

        MedInfo med = new MedInfo();
        med.setId(1L);
        med.setStatus(1);
        med.setIsPrescription(1);
        med.setRetailPrice(new BigDecimal("22.00"));

        when(batchMapper.selectById(10L)).thenReturn(batch);
        when(medInfoMapper.selectById(1L)).thenReturn(med);
        when(batchMapper.deductQuantityAtomically(10L, 3)).thenReturn(1);

        StockService.SaleDeductionResult result = stockService.deductBatchForSale(10L, 3);
        assertEquals(1L, result.medicineId());
        assertEquals("B202601", result.batchNo());
        assertTrue(result.isPrescription());

        // 模拟高并发下原子扣减返回 0（已被其他收银台抢扣）
        MedStockBatch depleted = new MedStockBatch();
        depleted.setId(10L);
        depleted.setMedicineId(1L);
        depleted.setBatchNo("B202601");
        depleted.setQuantity(1);
        depleted.setSaleLocked(0);
        depleted.setExpireDate(LocalDate.now().plusMonths(6));

        when(batchMapper.selectById(10L)).thenReturn(batch, depleted);
        when(batchMapper.deductQuantityAtomically(10L, 3)).thenReturn(0);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> stockService.deductBatchForSale(10L, 3));
        assertTrue(ex.getMessage().contains("库存不足"));
    }

    @Test
    void stockAdjust_lockedBatchCannotIncrease_andZeroPublishesEvent() {
        StockService stockService = new StockService(batchMapper, medInfoMapper, eventPublisher);

        MedStockBatch lockedBatch = new MedStockBatch();
        lockedBatch.setId(20L);
        lockedBatch.setQuantity(10);
        lockedBatch.setSaleLocked(1);
        when(batchMapper.selectById(20L)).thenReturn(lockedBatch);

        assertThrows(BusinessException.class,
                () -> stockService.adjustBatchQuantity(20L, 12, 2L));

        stockService.adjustBatchQuantity(20L, 0, 2L);
        assertEquals(0, lockedBatch.getQuantity());
        verify(eventPublisher).publishEvent(any(StockZeroedEvent.class));
    }

    @Test
    void outbound_mergesDuplicateBatchesAndRequiresPrescriptionNoteForRx() {
        StockService stockService = new StockService(batchMapper, medInfoMapper, eventPublisher);
        OutboundService outboundService = new OutboundService(outboundMapper, outboundItemMapper, stockService);

        MedStockBatch batch = new MedStockBatch();
        batch.setId(10L);
        batch.setMedicineId(1L);
        batch.setBatchNo("B01");
        batch.setQuantity(10);
        batch.setSaleLocked(0);
        batch.setExpireDate(LocalDate.now().plusMonths(6));

        MedInfo rxMed = new MedInfo();
        rxMed.setId(1L);
        rxMed.setStatus(1);
        rxMed.setIsPrescription(1);
        rxMed.setRetailPrice(new BigDecimal("15.00"));

        when(batchMapper.selectById(10L)).thenReturn(batch);
        when(medInfoMapper.selectById(1L)).thenReturn(rxMed);
        when(batchMapper.deductQuantityAtomically(10L, 3)).thenReturn(1);

        OutboundCreateRequest.Item item1 = new OutboundCreateRequest.Item();
        item1.setBatchId(10L);
        item1.setQuantity(2);
        OutboundCreateRequest.Item item2 = new OutboundCreateRequest.Item();
        item2.setBatchId(10L);
        item2.setQuantity(1);

        OutboundCreateRequest rxWithoutNote = new OutboundCreateRequest();
        rxWithoutNote.setCustomerName("张三");
        rxWithoutNote.setPrescriptionNote("   ");
        rxWithoutNote.setItems(List.of(item1, item2));

        BusinessException ex = assertThrows(BusinessException.class,
                () -> outboundService.createSaleOrder(3L, rxWithoutNote));
        assertTrue(ex.getMessage().contains("处方药"));

        // 填写处方备注后放行并正确汇总金额
        rxWithoutNote.setPrescriptionNote("社区医院处方 #001");
        String orderNo = outboundService.createSaleOrder(3L, rxWithoutNote);
        assertTrue(orderNo.startsWith("OUT"));

        ArgumentCaptor<MedOutbound> captor = ArgumentCaptor.forClass(MedOutbound.class);
        verify(outboundMapper).updateById(captor.capture());
        assertEquals(new BigDecimal("45.00"), captor.getValue().getTotalAmount());
        verify(outboundItemMapper, times(2)).insert(any(MedOutboundItem.class));
        verify(batchMapper, times(2)).deductQuantityAtomically(10L, 3);
    }

    @Test
    void inbound_validatesSupplierMedicineDatesAndPublishesEvent() {
        InboundService inboundService = new InboundService(
                inboundMapper, inboundItemMapper, batchMapper, supplierMapper, medInfoMapper, eventPublisher);

        MedSupplier disabledSup = new MedSupplier();
        disabledSup.setId(1L);
        disabledSup.setStatus(0);
        when(supplierMapper.selectById(1L)).thenReturn(disabledSup);

        InboundCreateRequest req = new InboundCreateRequest();
        req.setSupplierId(1L);
        InboundCreateRequest.Item item = new InboundCreateRequest.Item();
        item.setMedicineId(1L);
        item.setBatchNo(" 20261201 ");
        item.setManufactureDate(LocalDate.now());
        item.setExpireDate(LocalDate.now().plusYears(2));
        item.setQuantity(20);
        item.setUnitPrice(new BigDecimal("10.00"));
        req.setItems(List.of(item));

        assertThrows(BusinessException.class, () -> inboundService.createInbound(2L, req));

        // 切换为正常合作供应商与在售药品，测试同批号不同效期拦截
        MedSupplier activeSup = new MedSupplier();
        activeSup.setId(1L);
        activeSup.setStatus(1);
        when(supplierMapper.selectById(1L)).thenReturn(activeSup);

        MedInfo activeMed = new MedInfo();
        activeMed.setId(1L);
        activeMed.setStatus(1);
        when(medInfoMapper.selectById(1L)).thenReturn(activeMed);

        MedStockBatch existingDiffExpire = new MedStockBatch();
        existingDiffExpire.setId(5L);
        existingDiffExpire.setMedicineId(1L);
        existingDiffExpire.setBatchNo("20261201");
        existingDiffExpire.setSaleLocked(0);
        existingDiffExpire.setManufactureDate(LocalDate.now().minusMonths(1));
        existingDiffExpire.setExpireDate(LocalDate.now().plusYears(1));
        existingDiffExpire.setQuantity(10);
        when(batchMapper.selectOne(any())).thenReturn(existingDiffExpire);

        BusinessException diffEx = assertThrows(BusinessException.class,
                () -> inboundService.createInbound(2L, req));
        assertTrue(diffEx.getMessage().contains("生产日期/有效期不一致"));

        // 全新批号正常入库并发布完成事件
        when(batchMapper.selectOne(any())).thenReturn(null);
        String orderNo = inboundService.createInbound(2L, req);
        assertTrue(orderNo.startsWith("IN"));
        verify(inboundMapper, times(2)).insert(any(MedInbound.class));
        verify(eventPublisher).publishEvent(any(InboundCompletedEvent.class));
    }

    @Test
    void medicineAndSupplierDelete_blocksWhenHistoryExists() {
        AlertTaskService alertTaskService = new AlertTaskService(alertTaskMapper);
        MedicineService medicineService = new MedicineService(
                medInfoMapper, categoryMapper, supplierMapper, batchMapper,
                inboundMapper, inboundItemMapper, alertTaskService);

        when(batchMapper.selectCount(any())).thenReturn(0L, 1L);
        BusinessException medEx = assertThrows(BusinessException.class,
                () -> medicineService.deleteMedicine(1L));
        assertTrue(medEx.getMessage().contains("停售"));

        when(inboundMapper.selectCount(any())).thenReturn(1L);
        BusinessException supEx = assertThrows(BusinessException.class,
                () -> medicineService.deleteSupplier(1L));
        assertTrue(supEx.getMessage().contains("已停用"));
    }

    @Test
    void adminUser_rejectsInvalidRoleAndSelfDisable() {
        AdminUserService adminUserService = new AdminUserService(sysUserMapper);

        SysUser badRole = new SysUser();
        badRole.setUsername("hacker");
        badRole.setRealName("测试");
        badRole.setRole("SUPER_ADMIN");
        assertThrows(BusinessException.class, () -> adminUserService.saveUser(1L, badRole));

        SysUser dbAdmin = new SysUser();
        dbAdmin.setId(1L);
        dbAdmin.setRole("ADMIN");
        dbAdmin.setStatus(1);
        when(sysUserMapper.selectById(1L)).thenReturn(dbAdmin);

        SysUser selfDisable = new SysUser();
        selfDisable.setId(1L);
        selfDisable.setRealName("张店长");
        selfDisable.setRole("ADMIN");
        selfDisable.setStatus(0);
        assertThrows(BusinessException.class, () -> adminUserService.saveUser(1L, selfDisable));
    }

    @Test
    void alertTask_closesPendingTasksOnDomainEvents() {
        AlertTaskService alertTaskService = new AlertTaskService(alertTaskMapper);

        MedAlertTask restockTask = new MedAlertTask();
        restockTask.setId(100L);
        restockTask.setStatus("PENDING");
        when(alertTaskMapper.selectList(any())).thenReturn(List.of(restockTask));

        alertTaskService.onInboundCompleted(new InboundCompletedEvent(Set.of(1L), "IN2026121501", 2L));
        assertEquals("DONE", restockTask.getStatus());
        assertEquals(2L, restockTask.getHandledBy());
        assertTrue(restockTask.getHandleNote().contains("IN2026121501"));
    }
}
