package com.medicine.modules.pharmacist.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.medicine.modules.pharmacist.entity.MedInfo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * Mapper 接口：药品基础信息表操作
 */
public interface MedInfoMapper extends BaseMapper<MedInfo> {

    @Select("""
        SELECT m.*,
               c.name AS categoryName,
               COALESCE(SUM(CASE WHEN b.expire_date >= CURDATE() AND b.sale_locked = 0 THEN b.quantity ELSE 0 END), 0) AS totalStock
        FROM med_info m
        LEFT JOIN med_category c ON m.category_id = c.id
        LEFT JOIN med_stock_batch b ON m.id = b.medicine_id
        WHERE (#{keyword} IS NULL OR #{keyword} = '' OR m.name LIKE CONCAT('%', #{keyword}, '%') OR m.code LIKE CONCAT('%', #{keyword}, '%'))
          AND (#{categoryId} IS NULL OR m.category_id = #{categoryId})
        GROUP BY m.id
        ORDER BY m.id DESC
    """)
    List<MedInfo> selectMedicineWithStock(@Param("keyword") String keyword, @Param("categoryId") Long categoryId);
}
