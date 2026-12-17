package com.medicine.modules.cashier.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.medicine.modules.cashier.entity.MedOutbound;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Mapper 接口：销售出库主表操作
 */
public interface MedOutboundMapper extends BaseMapper<MedOutbound> {

    @Select("""
        SELECT o.id, o.order_no AS orderNo, o.operator_id AS operatorId, u.real_name AS operatorName,
               u.status AS operatorStatus,
               o.customer_name AS customerName, o.prescription_note AS prescriptionNote,
               o.total_amount AS totalAmount, o.create_time AS createTime
        FROM med_outbound o
        LEFT JOIN sys_user u ON o.operator_id = u.id
        ORDER BY o.create_time DESC, o.id DESC
    """)
    List<Map<String, Object>> selectOutboundList();

    @Select("SELECT COALESCE(SUM(total_amount), 0) FROM med_outbound WHERE DATE(create_time) = CURDATE()")
    BigDecimal selectTodaySalesAmount();

    @Select("SELECT COUNT(*) FROM med_outbound WHERE DATE(create_time) = CURDATE()")
    Integer selectTodayOrderCount();

    @Select("""
        SELECT DATE_FORMAT(create_time, '%m-%d') AS saleDate,
               COALESCE(SUM(total_amount), 0) AS amount,
               COUNT(*) AS orderCount
        FROM med_outbound
        WHERE create_time >= DATE_SUB(CURDATE(), INTERVAL 6 DAY)
        GROUP BY DATE(create_time), DATE_FORMAT(create_time, '%m-%d')
        ORDER BY DATE(create_time) ASC
    """)
    List<Map<String, Object>> selectLast7DaysTrend();

    @Select("""
        SELECT saleDate, amount, orderCount FROM (
            SELECT DATE(create_time) AS rawDate,
                   DATE_FORMAT(create_time, '%m-%d') AS saleDate,
                   COALESCE(SUM(total_amount), 0) AS amount,
                   COUNT(*) AS orderCount
            FROM med_outbound
            GROUP BY DATE(create_time), DATE_FORMAT(create_time, '%m-%d')
            ORDER BY rawDate DESC
            LIMIT 7
        ) t
        ORDER BY rawDate ASC
    """)
    List<Map<String, Object>> selectRecent7SalesDaysTrend();
}
