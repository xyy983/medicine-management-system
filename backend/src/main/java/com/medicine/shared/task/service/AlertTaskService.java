package com.medicine.shared.task.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.medicine.common.BusinessException;
import com.medicine.shared.event.InboundCompletedEvent;
import com.medicine.shared.event.StockZeroedEvent;
import com.medicine.shared.task.entity.MedAlertTask;
import com.medicine.shared.task.mapper.MedAlertTaskMapper;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 共享协作中枢：管理跨角色预警任务池（按岗位角色流转），并监听领域事件自动闭环任务
 */
@Service
public class AlertTaskService {

    private final MedAlertTaskMapper taskMapper;

    public AlertTaskService(MedAlertTaskMapper taskMapper) {
        this.taskMapper = taskMapper;
    }

    public List<Map<String, Object>> listTasks(String status, String targetRole) {
        return taskMapper.selectTaskDetails(status, targetRole);
    }

    public long countPending(String targetRole) {
        LambdaQueryWrapper<MedAlertTask> wrapper = new LambdaQueryWrapper<MedAlertTask>()
                .eq(MedAlertTask::getStatus, "PENDING");
        if (StringUtils.hasText(targetRole)) {
            wrapper.eq(MedAlertTask::getTargetRole, targetRole);
        }
        Long count = taskMapper.selectCount(wrapper);
        return count != null ? count : 0L;
    }

    public boolean hasTasksForMedicine(Long medicineId) {
        Long count = taskMapper.selectCount(new LambdaQueryWrapper<MedAlertTask>()
                .eq(MedAlertTask::getMedicineId, medicineId));
        return count != null && count > 0;
    }

    public MedAlertTask getByIdOrThrow(Long taskId) {
        MedAlertTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException("任务不存在");
        }
        return task;
    }

    /**
     * 店长派发或升级补货任务（防重复去重）
     */
    public String createOrUpgradeRestockTask(Long medicineId, Integer suggestQty, String remark, Long creatorId) {
        MedAlertTask existing = taskMapper.selectOne(new LambdaQueryWrapper<MedAlertTask>()
                .eq(MedAlertTask::getMedicineId, medicineId)
                .in(MedAlertTask::getTaskType, List.of("RESTOCK", "SHORTAGE_REPORT"))
                .eq(MedAlertTask::getStatus, "PENDING")
                .last("LIMIT 1"));

        if (existing != null) {
            existing.setTaskType("RESTOCK");
            existing.setSuggestQty(suggestQty);
            existing.setRemark(StringUtils.hasText(remark) ? remark : "店长已更新补货指令");
            existing.setCreatedBy(creatorId);
            existing.setCreateTime(LocalDateTime.now());
            taskMapper.updateById(existing);
            return "已更新该药品的待处理补货指令";
        }

        MedAlertTask task = new MedAlertTask();
        task.setTaskType("RESTOCK");
        task.setTargetRole("PHARMACIST");
        task.setMedicineId(medicineId);
        task.setSuggestQty(suggestQty);
        task.setRemark(StringUtils.hasText(remark) ? remark : "库存低于安全下限，请尽快采购补货");
        task.setStatus("PENDING");
        task.setCreatedBy(creatorId);
        taskMapper.insert(task);
        return "补货指令已派发至药师岗位池";
    }

    /**
     * 店长派发或更新下架清零任务（防重复去重）
     */
    public String createOrUpdateRemoveBatchTask(Long medicineId, Long batchId, String remark, Long creatorId) {
        MedAlertTask existing = taskMapper.selectOne(new LambdaQueryWrapper<MedAlertTask>()
                .eq(MedAlertTask::getBatchId, batchId)
                .eq(MedAlertTask::getTaskType, "REMOVE_BATCH")
                .eq(MedAlertTask::getStatus, "PENDING")
                .last("LIMIT 1"));

        if (existing != null) {
            if (StringUtils.hasText(remark)) {
                existing.setRemark(remark);
            }
            existing.setCreatedBy(creatorId);
            existing.setCreateTime(LocalDateTime.now());
            taskMapper.updateById(existing);
            return "该批次已禁售锁定，并已更新待办下架说明";
        }

        MedAlertTask task = new MedAlertTask();
        task.setTaskType("REMOVE_BATCH");
        task.setTargetRole("PHARMACIST");
        task.setMedicineId(medicineId);
        task.setBatchId(batchId);
        task.setRemark(StringUtils.hasText(remark) ? remark : "请及时核查下架并做报损清零处理");
        task.setStatus("PENDING");
        task.setCreatedBy(creatorId);
        taskMapper.insert(task);
        return "已禁售锁定该批次，下架任务已派发至药师";
    }

    /**
     * 收银员上报缺货（防刷屏去重）
     */
    public void createShortageReportTask(Long medicineId, Integer suggestQty, String remark, Long creatorId) {
        Long exists = taskMapper.selectCount(new LambdaQueryWrapper<MedAlertTask>()
                .eq(MedAlertTask::getMedicineId, medicineId)
                .in(MedAlertTask::getTaskType, List.of("RESTOCK", "SHORTAGE_REPORT"))
                .eq(MedAlertTask::getStatus, "PENDING"));
        if (exists != null && exists > 0) {
            throw new BusinessException("该药品已有待处理的补货/报缺任务，无需重复上报");
        }

        MedAlertTask task = new MedAlertTask();
        task.setTaskType("SHORTAGE_REPORT");
        task.setTargetRole("PHARMACIST");
        task.setMedicineId(medicineId);
        task.setSuggestQty(suggestQty);
        task.setRemark(StringUtils.hasText(remark) ? remark : "前台零售已售罄/缺货，请尽快安排补货");
        task.setStatus("PENDING");
        task.setCreatedBy(creatorId);
        taskMapper.insert(task);
    }

    /**
     * 监听药师模块发布的【采购入库完成事件】，自动闭环对应药品的补货/报缺待办
     */
    @EventListener
    public void onInboundCompleted(InboundCompletedEvent event) {
        if (event.medicineIds() == null || event.medicineIds().isEmpty()) {
            return;
        }
        List<MedAlertTask> pendingTasks = taskMapper.selectList(new LambdaQueryWrapper<MedAlertTask>()
                .in(MedAlertTask::getMedicineId, event.medicineIds())
                .in(MedAlertTask::getTaskType, List.of("RESTOCK", "SHORTAGE_REPORT"))
                .eq(MedAlertTask::getStatus, "PENDING"));
        LocalDateTime now = LocalDateTime.now();
        for (MedAlertTask task : pendingTasks) {
            task.setStatus("DONE");
            task.setHandledBy(event.operatorId());
            task.setHandledTime(now);
            task.setHandleNote("已采购入库（单号：" + event.orderNo() + "）");
            taskMapper.updateById(task);
        }
    }

    /**
     * 监听药师模块发布的【库存批次清零事件】，自动闭环对应批次的下架待办
     */
    @EventListener
    public void onStockZeroed(StockZeroedEvent event) {
        if (event.batchId() == null) {
            return;
        }
        List<MedAlertTask> pendingTasks = taskMapper.selectList(new LambdaQueryWrapper<MedAlertTask>()
                .eq(MedAlertTask::getBatchId, event.batchId())
                .eq(MedAlertTask::getTaskType, "REMOVE_BATCH")
                .eq(MedAlertTask::getStatus, "PENDING"));
        LocalDateTime now = LocalDateTime.now();
        String note = StringUtils.hasText(event.handleNote()) ? event.handleNote() : "盘点清零完成";
        for (MedAlertTask task : pendingTasks) {
            task.setStatus("DONE");
            task.setHandledBy(event.operatorId());
            task.setHandledTime(now);
            task.setHandleNote(note);
            taskMapper.updateById(task);
        }
    }
}
