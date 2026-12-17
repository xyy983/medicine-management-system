-- ============================================================================
-- 医药管理系统 数据库初始化脚本
-- 适用数据库：MySQL 8.0+ / 9.x
-- 字符集：utf8mb4
-- ============================================================================

CREATE DATABASE IF NOT EXISTS medicine_db
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE medicine_db;

-- 1. 系统用户表
DROP TABLE IF EXISTS med_alert_task;
DROP TABLE IF EXISTS med_outbound_item;
DROP TABLE IF EXISTS med_outbound;
DROP TABLE IF EXISTS med_inbound_item;
DROP TABLE IF EXISTS med_inbound;
DROP TABLE IF EXISTS med_stock_batch;
DROP TABLE IF EXISTS med_info;
DROP TABLE IF EXISTS med_supplier;
DROP TABLE IF EXISTS med_category;
DROP TABLE IF EXISTS sys_user;

CREATE TABLE sys_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '用户ID',
    username VARCHAR(50) NOT NULL UNIQUE COMMENT '登录账号',
    password VARCHAR(128) NOT NULL COMMENT '密码(SHA-256加密)',
    real_name VARCHAR(50) NOT NULL COMMENT '真实姓名',
    role VARCHAR(20) NOT NULL DEFAULT 'CASHIER' COMMENT '角色: ADMIN-管理员, PHARMACIST-药师/库管, CASHIER-收银员',
    phone VARCHAR(20) COMMENT '联系电话',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态: 1-启用, 0-禁用',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='系统用户表';

-- 2. 药品分类表
CREATE TABLE med_category (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '分类ID',
    name VARCHAR(50) NOT NULL UNIQUE COMMENT '分类名称',
    sort_order INT NOT NULL DEFAULT 0 COMMENT '排序号',
    description VARCHAR(200) COMMENT '分类说明'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='药品分类表';

-- 3. 供应商表
CREATE TABLE med_supplier (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '供应商ID',
    name VARCHAR(100) NOT NULL COMMENT '供应商名称',
    contact_person VARCHAR(50) COMMENT '联系人',
    phone VARCHAR(20) COMMENT '联系电话',
    address VARCHAR(200) COMMENT '地址',
    license_no VARCHAR(80) COMMENT '药品经营许可证号',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态: 1-合作中, 0-停用',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='供应商信息表';

-- 4. 药品基础信息表
CREATE TABLE med_info (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '药品ID',
    code VARCHAR(40) NOT NULL UNIQUE COMMENT '药品编码',
    name VARCHAR(100) NOT NULL COMMENT '药品通用名称',
    category_id BIGINT NOT NULL COMMENT '所属分类ID',
    spec VARCHAR(60) NOT NULL COMMENT '规格(如 0.25g*24粒/盒)',
    unit VARCHAR(20) NOT NULL DEFAULT '盒' COMMENT '计价单位(盒/瓶/袋)',
    manufacturer VARCHAR(100) NOT NULL COMMENT '生产厂家',
    approval_no VARCHAR(60) COMMENT '批准文号(如 国药准字H11020001)',
    is_prescription TINYINT NOT NULL DEFAULT 0 COMMENT '是否处方药: 1-处方药(Rx), 0-非处方药(OTC)',
    purchase_price DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '参考进价(元)',
    retail_price DECIMAL(10, 2) NOT NULL DEFAULT 0.00 COMMENT '建议零售价(元)',
    min_stock INT NOT NULL DEFAULT 20 COMMENT '最低库存预警值',
    status TINYINT NOT NULL DEFAULT 1 COMMENT '状态: 1-在售, 0-停售',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    CONSTRAINT fk_med_category FOREIGN KEY (category_id) REFERENCES med_category(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='药品基础信息表';

-- 5. 药品库存批次表（核心表：按批号和有效期管理库存）
CREATE TABLE med_stock_batch (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '批次库存ID',
    medicine_id BIGINT NOT NULL COMMENT '药品ID',
    batch_no VARCHAR(50) NOT NULL COMMENT '生产批号',
    supplier_id BIGINT COMMENT '最近供货商ID',
    manufacture_date DATE NOT NULL COMMENT '生产日期',
    expire_date DATE NOT NULL COMMENT '有效期至',
    purchase_price DECIMAL(10, 2) NOT NULL COMMENT '该批次进价(元)',
    quantity INT NOT NULL DEFAULT 0 COMMENT '当前库存数量',
    sale_locked TINYINT NOT NULL DEFAULT 0 COMMENT '禁售锁定: 1-已禁售下架, 0-正常',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '入库时间',
    UNIQUE KEY uk_med_batch (medicine_id, batch_no),
    CONSTRAINT fk_batch_med FOREIGN KEY (medicine_id) REFERENCES med_info(id),
    CONSTRAINT fk_batch_sup FOREIGN KEY (supplier_id) REFERENCES med_supplier(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='药品库存批次表';

-- 6. 采购入库主表
CREATE TABLE med_inbound (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '入库单ID',
    order_no VARCHAR(40) NOT NULL UNIQUE COMMENT '入库单号',
    supplier_id BIGINT NOT NULL COMMENT '供应商ID',
    operator_id BIGINT NOT NULL COMMENT '操作员ID',
    total_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00 COMMENT '入库总金额(元)',
    remark VARCHAR(255) COMMENT '备注',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '入库时间',
    CONSTRAINT fk_in_sup FOREIGN KEY (supplier_id) REFERENCES med_supplier(id),
    CONSTRAINT fk_in_user FOREIGN KEY (operator_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采购入库单主表';

-- 7. 采购入库明细表
CREATE TABLE med_inbound_item (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '明细ID',
    inbound_id BIGINT NOT NULL COMMENT '入库单ID',
    medicine_id BIGINT NOT NULL COMMENT '药品ID',
    batch_no VARCHAR(50) NOT NULL COMMENT '生产批号',
    manufacture_date DATE NOT NULL COMMENT '生产日期',
    expire_date DATE NOT NULL COMMENT '有效期至',
    quantity INT NOT NULL COMMENT '入库数量',
    unit_price DECIMAL(10, 2) NOT NULL COMMENT '进货单价(元)',
    subtotal DECIMAL(12, 2) NOT NULL COMMENT '小计金额(元)',
    CONSTRAINT fk_in_item_main FOREIGN KEY (inbound_id) REFERENCES med_inbound(id),
    CONSTRAINT fk_in_item_med FOREIGN KEY (medicine_id) REFERENCES med_info(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采购入库明细表';

-- 8. 销售出库主表
CREATE TABLE med_outbound (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '销售单ID',
    order_no VARCHAR(40) NOT NULL UNIQUE COMMENT '销售单号',
    operator_id BIGINT NOT NULL COMMENT '收银/发药员ID',
    customer_name VARCHAR(50) DEFAULT '零售顾客' COMMENT '顾客/患者姓名',
    prescription_note VARCHAR(255) COMMENT '处方备注(处方药登记)',
    total_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00 COMMENT '销售总金额(元)',
    create_time DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '销售时间',
    CONSTRAINT fk_out_user FOREIGN KEY (operator_id) REFERENCES sys_user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='销售出库单主表';

-- 9. 销售出库明细表
CREATE TABLE med_outbound_item (
    id BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '明细ID',
    outbound_id BIGINT NOT NULL COMMENT '销售单ID',
    medicine_id BIGINT NOT NULL COMMENT '药品ID',
    batch_id BIGINT NOT NULL COMMENT '批次库存ID',
    batch_no VARCHAR(50) NOT NULL COMMENT '批号',
    quantity INT NOT NULL COMMENT '销售数量',
    unit_price DECIMAL(10, 2) NOT NULL COMMENT '销售单价(元)',
    subtotal DECIMAL(12, 2) NOT NULL COMMENT '小计金额(元)',
    CONSTRAINT fk_out_item_main FOREIGN KEY (outbound_id) REFERENCES med_outbound(id),
    CONSTRAINT fk_out_item_med FOREIGN KEY (medicine_id) REFERENCES med_info(id),
    CONSTRAINT fk_out_item_batch FOREIGN KEY (batch_id) REFERENCES med_stock_batch(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='销售出库明细表';

-- 10. 预警与跨角色协作任务表（店长派单补货/下架、收银员报缺 -> 药师岗位池继承执行）
CREATE TABLE med_alert_task (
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预警与协作任务表';

-- ============================================================================
-- 初始化演示数据（默认密码均为 123456，SHA-256值为 8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92）
-- ============================================================================

INSERT INTO sys_user (username, password, real_name, role, phone, status) VALUES
('admin', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '张店长', 'ADMIN', '13800000001', 1),
('pharmacist', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '李药师', 'PHARMACIST', '13800000002', 1),
('cashier', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', '王收银', 'CASHIER', '13800000003', 1);

INSERT INTO med_category (name, sort_order, description) VALUES
('感冒解热', 1, '感冒、退烧、止咳类常用药品'),
('抗菌消炎', 2, '抗生素及抗感染类药品'),
('消化系统', 3, '胃肠不适、助消化、止泻类药品'),
('心血管用药', 4, '降压、降脂、慢病长期用药'),
('中成药', 5, '清热解毒、调理类中成药制剂'),
('维生素及保健', 6, '维生素、矿物质补充剂');

INSERT INTO med_supplier (name, contact_person, phone, address, license_no, status) VALUES
('华润医药商业集团有限公司', '陈经理', '010-88123456', '北京市东城区安定门外大街', '京AA0100123', 1),
('国药控股安徽有限公司', '周主管', '0551-65128899', '安徽省合肥市高新区科学大道', '皖AA5510088', 1),
('九州通医药集团股份有限公司', '刘业务', '027-84667788', '湖北省武汉市汉阳区龙阳大道', '鄂AA0270066', 1);

INSERT INTO med_info (code, name, category_id, spec, unit, manufacturer, approval_no, is_prescription, purchase_price, retail_price, min_stock, status) VALUES
('MED-1001', '布洛芬缓释胶囊', 1, '0.3g*20粒/盒', '盒', '中美天津史克制药有限公司', '国药准字H10900089', 0, 14.50, 22.00, 30, 1),
('MED-1002', '连花清瘟胶囊', 5, '0.35g*24粒/盒', '盒', '石家庄以岭药业股份有限公司', '国药准字Z20040063', 0, 11.00, 18.50, 40, 1),
('MED-1003', '阿莫西林胶囊', 2, '0.25g*24粒/盒', '盒', '珠海联邦制药股份有限公司', '国药准字H44021358', 1, 8.20, 15.00, 30, 1),
('MED-1004', '奥美拉唑肠溶胶囊', 3, '20mg*14粒/盒', '盒', '阿斯利康制药有限公司', '国药准字H20033444', 1, 18.00, 29.80, 25, 1),
('MED-1005', '阿托伐他汀钙片', 4, '20mg*7片/盒', '盒', '辉瑞制药有限公司', '国药准字H20051408', 1, 24.00, 38.00, 20, 1),
('MED-1006', '板蓝根颗粒', 5, '10g*20袋/盒', '盒', '广州白云山和记黄埔中药有限公司', '国药准字Z44020019', 0, 9.50, 16.00, 35, 1),
('MED-1007', '蒙脱石散', 3, '3g*10袋/盒', '盒', '博福-益普生(天津)制药有限公司', '国药准字H20000690', 0, 13.00, 21.50, 20, 1),
('MED-1008', '维生素C泡腾片', 6, '1g*20片/管', '管', '拜耳医药保健有限公司', '国药准字H10950275', 0, 19.00, 32.00, 20, 1),
('MED-1009', '头孢克肟分散片', 2, '0.1g*12片/盒', '盒', '广州白云山制药总厂', '国药准字H20052391', 1, 16.50, 28.00, 25, 1),
('MED-1010', '氯雷他定片', 1, '10mg*6片/盒', '盒', '拜耳医药(上海)有限公司', '国药准字H10970410', 0, 12.00, 21.00, 25, 1);

-- 批次库存数据（包含正常库存、低库存、近效期和已过期批次，方便演示预警功能）
INSERT INTO med_stock_batch (medicine_id, batch_no, supplier_id, manufacture_date, expire_date, purchase_price, quantity) VALUES
(1, '20260301', 1, '2026-03-01', '2028-02-28', 14.50, 85),
(2, '20260410', 2, '2026-04-10', '2028-04-09', 11.00, 120),
(3, '20250201', 1, '2025-02-01', '2027-01-15', 8.20, 45),   -- 近效期（不足90天）
(4, '20260515', 2, '2026-05-15', '2028-05-14', 18.00, 12),   -- 低库存（低于25）
(5, '20260601', 1, '2026-06-01', '2028-05-31', 24.00, 50),
(6, '20241001', 3, '2024-10-01', '2026-10-01', 9.50, 15),    -- 已过期批次
(6, '20260720', 3, '2026-07-20', '2028-07-19', 9.50, 60),
(7, '20260501', 2, '2026-05-01', '2028-04-30', 13.00, 40),
(8, '20260801', 3, '2026-08-01', '2028-07-31', 19.00, 55),
(9, '20250120', 1, '2025-01-20', '2027-01-10', 16.50, 18),   -- 近效期且低库存
(10, '20260618', 2, '2026-06-18', '2028-06-17', 12.00, 65);

-- 示例入库单
INSERT INTO med_inbound (order_no, supplier_id, operator_id, total_amount, remark, create_time) VALUES
('IN202611280001', 1, 2, 2432.50, '常规补货入库', DATE_SUB(NOW(), INTERVAL 3 DAY)),
('IN202611300001', 2, 2, 1840.00, '冬季感冒药备货', DATE_SUB(NOW(), INTERVAL 1 DAY));

INSERT INTO med_inbound_item (inbound_id, medicine_id, batch_no, manufacture_date, expire_date, quantity, unit_price, subtotal) VALUES
(1, 1, '20260301', '2026-03-01', '2028-02-28', 85, 14.50, 1232.50),
(1, 5, '20260601', '2026-06-01', '2028-05-31', 50, 24.00, 1200.00),
(2, 2, '20260410', '2026-04-10', '2028-04-09', 120, 11.00, 1320.00),
(2, 7, '20260501', '2026-05-01', '2028-04-30', 40, 13.00, 520.00);

-- 示例销售单（覆盖近几天，用于首页统计图表）
INSERT INTO med_outbound (order_no, operator_id, customer_name, prescription_note, total_amount, create_time) VALUES
('OUT202611260001', 3, '零售顾客', '', 62.50, DATE_SUB(NOW(), INTERVAL 5 DAY)),
('OUT202611270001', 3, '王建国', '社区门诊处方-咽炎', 74.00, DATE_SUB(NOW(), INTERVAL 4 DAY)),
('OUT202611280001', 3, '零售顾客', '', 88.00, DATE_SUB(NOW(), INTERVAL 3 DAY)),
('OUT202611290001', 3, '李梅', '慢病复诊处方', 114.00, DATE_SUB(NOW(), INTERVAL 2 DAY)),
('OUT202611300001', 3, '零售顾客', '', 104.50, DATE_SUB(NOW(), INTERVAL 1 DAY)),
('OUT202612010001', 3, '赵先生', '', 81.00, NOW());

INSERT INTO med_outbound_item (outbound_id, medicine_id, batch_id, batch_no, quantity, unit_price, subtotal) VALUES
(1, 1, 1, '20260301', 2, 22.00, 44.00),
(1, 2, 2, '20260410', 1, 18.50, 18.50),
(2, 3, 3, '20250201', 2, 15.00, 30.00),
(2, 1, 1, '20260301', 2, 22.00, 44.00),
(3, 1, 1, '20260301', 4, 22.00, 88.00),
(4, 5, 5, '20260601', 3, 38.00, 114.00),
(5, 2, 2, '20260410', 3, 18.50, 55.50),
(5, 6, 7, '20260720', 3, 16.00, 48.00),
(6, 8, 9, '20260801', 2, 32.00, 64.00),
(6, 2, 2, '20260410', 1, 18.50, 18.50);
