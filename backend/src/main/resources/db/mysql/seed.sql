-- MySQL 8.4 开发库种子数据（INSERT IGNORE，重启不覆盖已有业务数据）
INSERT IGNORE INTO sys_role (id, role_code, role_name, data_scope) VALUES
  (1, 'HQ_ADMIN', '总部超级管理员', 'ALL'),
  (2, 'HQ_OPS', '总部运营', 'ALL'),
  (3, 'HQ_FIN', '总部财务', 'ALL'),
  (4, 'FRANCHISEE_ADMIN', '加盟商管理员', 'FRANCHISEE'),
  (5, 'STORE_OP', '门店操作员', 'STORE');

-- 密码统一为 admin123（BCrypt）
INSERT IGNORE INTO sys_user (id, username, password, real_name, role_id) VALUES
  (1, 'admin', '$2a$10$GGRfpqAc51jC0.jDmcWF.uTESPrw1fdNLx39ymQ2aa7BnNu6bGBAe', '超级管理员', 1);

INSERT IGNORE INTO franchise_level (level_code, level_name, sort_no) VALUES
  ('NORMAL', '普通', 10),
  ('SILVER', '白银', 20),
  ('GOLD', '黄金', 30),
  ('DIAMOND', '钻石', 40);

INSERT IGNORE INTO franchisee (id, franchisee_code, name, contact_name, contact_phone, region, level_code, sign_date, deposit, status) VALUES
  (1, 'F0001', '芳华美颜连锁', '张莉', '13800000001', '浙江省杭州市', 'GOLD', '2025-03-01', 50000.00, 'NORMAL'),
  (2, 'F0002', '悦容健康管理', '王强', '13800000002', '江苏省南京市', 'NORMAL', '2025-06-15', 20000.00, 'NORMAL');

INSERT IGNORE INTO store (id, store_code, name, store_type, franchisee_id, address, contact_name, contact_phone, open_date) VALUES
  (1, 'S0001', '芳华美颜西湖店', 'JOIN', 1, '杭州市西湖区文三路 100 号', '陈敏', '13800000003', '2025-04-01'),
  (2, 'S0002', '方壶FangHu SPA(新嘉中心店)', 'JOIN', 1, '杭州市滨江区江南大道 200 号', '刘洋', '13800000004', '2025-05-10'),
  (3, 'S0003', '方壶直营旗舰店', 'DIRECT', NULL, '上海市静安区南京西路 300 号', '赵倩', '13800000005', '2024-12-01'),
  (4, 'S0004', '方壶FangHu SPA(滨江天街店)', 'JOIN', 1, '杭州市滨江区江汉路 1515 号滨江天街', '王磊', '13800000006', '2025-07-01');

-- 范围测试账号：总部运营 / 加盟商管理员（归属 F0001）/ 门店操作员（归属 S0001）
INSERT IGNORE INTO sys_user (id, username, password, real_name, role_id, franchisee_id, store_id) VALUES
  (2, 'ops01',   '$2a$10$GGRfpqAc51jC0.jDmcWF.uTESPrw1fdNLx39ymQ2aa7BnNu6bGBAe', '运营一号', 2, NULL, NULL),
  (3, 'fran01',  '$2a$10$GGRfpqAc51jC0.jDmcWF.uTESPrw1fdNLx39ymQ2aa7BnNu6bGBAe', '张莉',     4, 1,    NULL),
  (4, 'store01', '$2a$10$GGRfpqAc51jC0.jDmcWF.uTESPrw1fdNLx39ymQ2aa7BnNu6bGBAe', '陈敏',     5, NULL, 1);

-- 演示账号：总部 zongbu / 门店 mendian、mendian2，密码均为 123456
INSERT IGNORE INTO sys_user (id, username, password, real_name, role_id, franchisee_id, store_id) VALUES
  (5, 'zongbu',  '$2a$10$19lgFquoQVxoNfkzpOTWJui1VQEBH33rAf6XnZ798.7.PLaJ8VC5K', '总部测试', 1, NULL, NULL),
  (6, 'mendian', '$2a$10$19lgFquoQVxoNfkzpOTWJui1VQEBH33rAf6XnZ798.7.PLaJ8VC5K', '门店测试', 5, NULL, 2),
  (7, 'mendian2','$2a$10$19lgFquoQVxoNfkzpOTWJui1VQEBH33rAf6XnZ798.7.PLaJ8VC5K', '门店测试2', 5, NULL, 4);

-- 商品种子：stock_qty 为 NULL 表示无限库存
INSERT IGNORE INTO material (id, code, name, spec, unit, category, base_sale_price, direct_price, cost_price, warn_min_qty, stock_qty, image_url) VALUES
  (1, 'M0001', '精油·金',     '30ml/瓶', '瓶', '护理耗材', 128.00, 158.00, 60.00, 10.00, NULL,
   'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?image_size=square&prompt=essential%20oil%20bottle%20with%20golden%20label%20and%20gold%20cap%20luxury%20spa%20product%20white%20background'),
  (2, 'M0002', '艾灸贴',       '10片/盒', '盒', '护理耗材',  45.00,  58.00, 18.00, 20.00, 200.00,
   'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?image_size=square&prompt=box%20of%20moxibustion%20patches%20wellness%20product%20packaging%20white%20background'),
  (3, 'M0003', '竹纤维毛巾',   '70×35cm', '条', '门店耗材',  22.00,  28.00,  9.00, 30.00, NULL,
   'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?image_size=square&prompt=folded%20bamboo%20fiber%20spa%20towel%20beige%20white%20background'),
  (4, 'M0004', '精油·木',     '30ml/瓶', '瓶', '护理耗材', 128.00, 158.00, 60.00, 10.00, NULL,
   'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?image_size=square&prompt=essential%20oil%20bottle%20with%20green%20label%20and%20fresh%20leaves%20herbal%20spa%20product%20white%20background'),
  (5, 'M0005', '精油·水',     '30ml/瓶', '瓶', '护理耗材', 128.00, 158.00, 60.00, 10.00, NULL,
   'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?image_size=square&prompt=essential%20oil%20bottle%20with%20blue%20label%20and%20water%20droplets%20spa%20product%20white%20background'),
  (6, 'M0006', '精油·火',     '30ml/瓶', '瓶', '护理耗材', 128.00, 158.00, 60.00, 10.00, NULL,
   'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?image_size=square&prompt=essential%20oil%20bottle%20with%20warm%20red%20label%20and%20amber%20glow%20spa%20product%20white%20background'),
  (7, 'M0007', '精油·土',     '30ml/瓶', '瓶', '护理耗材', 128.00, 158.00, 60.00, 10.00, NULL,
   'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?image_size=square&prompt=essential%20oil%20bottle%20with%20earthy%20brown%20label%20and%20clay%20tones%20spa%20product%20white%20background'),
  (8, 'M0008', '美容短裤',     '均码',    '条', '门店耗材',  18.00,  22.00,  6.00, 20.00, NULL,
   'https://trae-api-cn.mchost.guru/api/ide/v1/text_to_image?image_size=square&prompt=folded%20black%20spa%20shorts%20disposable%20underwear%20packaging%20white%20background');

INSERT IGNORE INTO material_level_price (material_id, level_code, sale_price) VALUES
  (1, 'GOLD', 118.00),
  (2, 'GOLD', 40.00),
  (3, 'GOLD', 20.00),
  (4, 'GOLD', 118.00),
  (5, 'GOLD', 118.00),
  (6, 'GOLD', 118.00),
  (7, 'GOLD', 118.00),
  (8, 'GOLD', 18.00);

-- 门店人员：初始店长 + 美容师 A/B/C/D（演示门店 S0002）
INSERT IGNORE INTO store_staff (id, store_id, franchisee_id, staff_name, role_type, phone, status) VALUES
  (1, 2, 1, '店长',    'MANAGER',    '13900000001', 'ENABLED'),
  (2, 2, 1, '美容师A', 'BEAUTICIAN', '13900000002', 'ENABLED'),
  (3, 2, 1, '美容师B', 'BEAUTICIAN', '13900000003', 'ENABLED'),
  (4, 2, 1, '美容师C', 'BEAUTICIAN', '13900000004', 'ENABLED'),
  (5, 2, 1, '美容师D', 'BEAUTICIAN', '13900000005', 'ENABLED');

-- 卡项目录（总部统一定价，门店开卡时选择）
INSERT IGNORE INTO card_product (id, product_code, product_name, card_type, face_price, base_amount, gift_amount,
                                 total_times, gift_times, valid_months, commission_rate, service_commission_rate, status, remark) VALUES
  (1, 'CP0001', '深层补水次卡（10次）', 'TIMES',       1980.00,    0.00,   0.00, 10, 2, 12, 5.00,  8.00, 'ENABLED', '含 2 次赠送，赠送次数优先扣减'),
  (2, 'CP0002', '储值卡 5000',          'SAVED_VALUE', 5000.00, 5000.00, 500.00,  0, 0, 12, 3.00,  5.00, 'ENABLED', '充 5000 送 500'),
  (3, 'CP0003', '精油 SPA 疗程卡（6次）','TIMES',       2680.00,    0.00,   0.00,  6, 0, 12, 5.00, 10.00, 'ENABLED', '仅限开卡门店使用');

-- ---------- 预约排班演示数据（门店 S0002） ----------

-- 营业时间：周一至周日 09:00-21:00
INSERT IGNORE INTO store_business_hour (store_id, franchisee_id, weekday, open_time, close_time, closed) VALUES
  (2, 1, 1, '09:00:00', '21:00:00', 0),
  (2, 1, 2, '09:00:00', '21:00:00', 0),
  (2, 1, 3, '09:00:00', '21:00:00', 0),
  (2, 1, 4, '09:00:00', '21:00:00', 0),
  (2, 1, 5, '09:00:00', '21:00:00', 0),
  (2, 1, 6, '09:00:00', '21:00:00', 0),
  (2, 1, 7, '09:00:00', '21:00:00', 0);

-- 房间/床位
INSERT IGNORE INTO store_room (store_id, franchisee_id, room_name, room_type, status, sort_no) VALUES
  (2, 1, '房间1', 'ROOM', 'ENABLED', 10),
  (2, 1, '房间2', 'ROOM', 'ENABLED', 20);

-- 演示套餐（固定 id，避免重启重复插入）
INSERT IGNORE INTO store_package (id, store_id, franchisee_id, package_name, duration_minutes, price, status, remark) VALUES
  (1, 2, 1, '精油舒缓SPA', 90, 298.00, 'ENABLED', '预约演示套餐');
