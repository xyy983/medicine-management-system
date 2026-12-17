package com.medicine.modules.cashier.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.medicine.modules.cashier.entity.MedOutboundItem;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * Mapper 接口：销售出库明细表操作
 */
public interface MedOutboundItemMapper extends BaseMapper<MedOutboundItem> {

    @Select("""
        SELECT oi.id, oi.medicine_id AS medicineId, m.code AS medicineCode, m.name AS medicineName,
               m.spec, m.unit, oi.batch_no AS batchNo, oi.quantity, oi.unit_price AS unitPrice, oi.subtotal
        FROM med_outbound_item oi
        LEFT JOIN med_info m ON oi.medicine_id = m.id
        WHERE oi.outbound_id = #{outboundId}
    """)
    List<Map<String, Object>> selectItemsByOutboundId(@Param("outboundId") Long outboundId);

    @Select("""
        SELECT m.name AS medicineName, m.unit AS unit, SUM(oi.quantity) AS totalQty, SUM(oi.subtotal) AS totalSales
        FROM med_outbound_item oi
        INNER JOIN med_info m ON oi.medicine_id = m.id
        GROUP BY oi.medicine_id, m.name, m.unit
        ORDER BY totalQty DESC
        LIMIT 5
    """)
    List<Map<String, Object>> selectTopSellingMedicines();
}
