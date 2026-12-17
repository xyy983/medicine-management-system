package com.medicine.shared.task.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.medicine.shared.task.entity.MedAlertTask;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * Mapper 接口：预警与协作任务表操作
 */
public interface MedAlertTaskMapper extends BaseMapper<MedAlertTask> {

    @Select("""
        SELECT t.id, t.task_type AS taskType, t.target_role AS targetRole,
               t.medicine_id AS medicineId, m.code AS medicineCode, m.name AS medicineName,
               m.spec, m.unit, m.purchase_price AS purchasePrice,
               t.batch_id AS batchId, b.batch_no AS batchNo, b.expire_date AS expireDate,
               b.quantity AS batchQuantity, b.sale_locked AS saleLocked,
               t.suggest_qty AS suggestQty, t.remark, t.status,
               t.created_by AS createdBy, cu.real_name AS creatorName, cu.role AS creatorRole, cu.status AS creatorStatus,
               t.create_time AS createTime,
               t.handled_by AS handledBy, hu.real_name AS handlerName, hu.status AS handlerStatus,
               t.handled_time AS handledTime, t.handle_note AS handleNote
        FROM med_alert_task t
        INNER JOIN med_info m ON t.medicine_id = m.id
        LEFT JOIN med_stock_batch b ON t.batch_id = b.id
        LEFT JOIN sys_user cu ON t.created_by = cu.id
        LEFT JOIN sys_user hu ON t.handled_by = hu.id
        WHERE (#{status} IS NULL OR #{status} = '' OR t.status = #{status})
          AND (#{targetRole} IS NULL OR #{targetRole} = '' OR t.target_role = #{targetRole})
        ORDER BY CASE WHEN t.status = 'PENDING' THEN 0 ELSE 1 END,
                 t.create_time DESC, t.id DESC
    """)
    List<Map<String, Object>> selectTaskDetails(@Param("status") String status, @Param("targetRole") String targetRole);
}
