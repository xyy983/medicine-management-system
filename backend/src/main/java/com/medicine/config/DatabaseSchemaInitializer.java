package com.medicine.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 启动期数据库增量升级器（兼容 MySQL 8/9，无损自动补齐表和字段）
 */
@Component
public class DatabaseSchemaInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public DatabaseSchemaInitializer(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        // 1. 检查 med_stock_batch.sale_locked 字段是否存在（兼容 MySQL 8/9 语法）
        Integer colCount = jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = 'med_stock_batch'
                  AND COLUMN_NAME = 'sale_locked'
                """, Integer.class);
        if (colCount == null || colCount == 0) {
            jdbcTemplate.execute("""
                    ALTER TABLE med_stock_batch
                    ADD COLUMN sale_locked TINYINT NOT NULL DEFAULT 0 COMMENT '禁售锁定: 1-已禁售下架, 0-正常'
                    """);
        }

        // 2. 创建预警与协作任务表（若不存在）
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS med_alert_task (
                    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '任务ID',
                    task_type VARCHAR(30) NOT NULL COMMENT '任务类型: RESTOCK-店长派单补货, REMOVE_BATCH-店长指令下架, SHORTAGE_REPORT-收银员报缺',
                    target_role VARCHAR(20) NOT NULL DEFAULT 'PHARMACIST' COMMENT '目标处理岗位角色',
                    medicine_id BIGINT NOT NULL COMMENT '关联药品ID',
                    batch_id BIGINT COMMENT '关联库存批次ID(下架指令必填)',
                    suggest_qty INT COMMENT '建议补货数量',
                    remark VARCHAR(255) COMMENT '派单/报缺说明',
                    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT '任务状态: PENDING-待处理, DONE-已完成',
                    created_by BIGINT NOT NULL COMMENT '发起人用户ID',
                    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发起时间',
                    handled_by BIGINT COMMENT '处理人用户ID',
                    handled_time DATETIME COMMENT '处理完成时间',
                    handle_note VARCHAR(255) COMMENT '处理结果说明',
                    INDEX idx_task_role_status (target_role, status),
                    INDEX idx_task_med_status (medicine_id, status),
                    INDEX idx_task_batch_status (batch_id, status),
                    CONSTRAINT fk_task_med FOREIGN KEY (medicine_id) REFERENCES med_info(id),
                    CONSTRAINT fk_task_batch FOREIGN KEY (batch_id) REFERENCES med_stock_batch(id),
                    CONSTRAINT fk_task_creator FOREIGN KEY (created_by) REFERENCES sys_user(id),
                    CONSTRAINT fk_task_handler FOREIGN KEY (handled_by) REFERENCES sys_user(id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预警与协作任务表'
                """);
    }
}
