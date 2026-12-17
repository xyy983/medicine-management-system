package com.medicine.modules.pharmacist.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.medicine.modules.pharmacist.entity.MedStockBatch;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;
import java.util.Map;

/**
 * Mapper 接口：药品库存批次表操作
 */
public interface MedStockBatchMapper extends BaseMapper<MedStockBatch> {

    @Select("""
        SELECT b.id, b.medicine_id AS medicineId, m.code AS medicineCode, m.name AS medicineName,
               m.spec, m.unit, m.is_prescription AS isPrescription, m.retail_price AS retailPrice,
               m.min_stock AS minStock, m.status AS medicineStatus,
               b.batch_no AS batchNo, b.supplier_id AS supplierId,
               s.name AS supplierName, b.manufacture_date AS manufactureDate, b.expire_date AS expireDate,
               b.purchase_price AS purchasePrice, b.quantity, b.sale_locked AS saleLocked,
               DATEDIFF(b.expire_date, CURDATE()) AS remainDays
        FROM med_stock_batch b
        INNER JOIN med_info m ON b.medicine_id = m.id
        LEFT JOIN med_supplier s ON b.supplier_id = s.id
        WHERE (#{keyword} IS NULL OR #{keyword} = '' OR m.name LIKE CONCAT('%', #{keyword}, '%') OR b.batch_no LIKE CONCAT('%', #{keyword}, '%'))
          AND (#{onlyAvailable} = 0 OR (b.quantity > 0 AND b.expire_date >= CURDATE() AND b.sale_locked = 0 AND m.status = 1))
        ORDER BY b.expire_date ASC, b.id ASC
    """)
    List<Map<String, Object>> selectBatchDetails(@Param("keyword") String keyword, @Param("onlyAvailable") int onlyAvailable);

    /**
     * 原子条件扣减库存，防止高并发零售收银超卖或售卖刚被禁售/过期的批次
     */
    @Update("""
        UPDATE med_stock_batch
        SET quantity = quantity - #{quantity}
        WHERE id = #{batchId}
          AND quantity >= #{quantity}
          AND sale_locked = 0
          AND expire_date >= CURDATE()
    """)
    int deductQuantityAtomically(@Param("batchId") Long batchId, @Param("quantity") int quantity);
}
