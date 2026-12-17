package com.medicine.modules.pharmacist.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.medicine.modules.pharmacist.entity.MedInboundItem;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * Mapper 接口：采购入库明细表操作
 */
public interface MedInboundItemMapper extends BaseMapper<MedInboundItem> {

    @Select("""
        SELECT ii.id, ii.medicine_id AS medicineId, m.code AS medicineCode, m.name AS medicineName,
               m.spec, m.unit, ii.batch_no AS batchNo, ii.manufacture_date AS manufactureDate,
               ii.expire_date AS expireDate, ii.quantity, ii.unit_price AS unitPrice, ii.subtotal
        FROM med_inbound_item ii
        LEFT JOIN med_info m ON ii.medicine_id = m.id
        WHERE ii.inbound_id = #{inboundId}
    """)
    List<Map<String, Object>> selectItemsByInboundId(@Param("inboundId") Long inboundId);
}
