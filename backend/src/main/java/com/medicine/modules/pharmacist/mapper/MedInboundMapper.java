package com.medicine.modules.pharmacist.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.medicine.modules.pharmacist.entity.MedInbound;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * Mapper 接口：采购入库主表操作
 */
public interface MedInboundMapper extends BaseMapper<MedInbound> {

    @Select("""
        SELECT i.id, i.order_no AS orderNo, i.supplier_id AS supplierId, s.name AS supplierName,
               i.operator_id AS operatorId, u.real_name AS operatorName, u.status AS operatorStatus,
               i.total_amount AS totalAmount, i.remark, i.create_time AS createTime
        FROM med_inbound i
        LEFT JOIN med_supplier s ON i.supplier_id = s.id
        LEFT JOIN sys_user u ON i.operator_id = u.id
        ORDER BY i.create_time DESC, i.id DESC
    """)
    List<Map<String, Object>> selectInboundList();
}
