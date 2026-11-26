-- MySQL 8.4 开发库初始化（持久化），脚本可重复执行
CREATE TABLE IF NOT EXISTS sys_role (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  role_code  VARCHAR(32) NOT NULL UNIQUE,
  role_name  VARCHAR(32) NOT NULL,
  data_scope VARCHAR(16) NOT NULL,
  created_at DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS sys_user (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  username      VARCHAR(64) NOT NULL UNIQUE,
  password      VARCHAR(128) NOT NULL,
  real_name     VARCHAR(32),
  role_id       BIGINT NOT NULL,
  franchisee_id BIGINT,
  store_id      BIGINT,
  status        VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
  created_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS franchise_level (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  level_code  VARCHAR(16) NOT NULL UNIQUE,
  level_name  VARCHAR(32) NOT NULL,
  sort_no     INT DEFAULT 0,
  status      VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
  remark      VARCHAR(255),
  created_at  DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS franchisee (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  franchisee_code VARCHAR(16) NOT NULL UNIQUE,
  name            VARCHAR(64) NOT NULL UNIQUE,
  contact_name    VARCHAR(32) NOT NULL,
  contact_phone   VARCHAR(32) NOT NULL,
  region          VARCHAR(64),
  address         VARCHAR(128),
  level_code      VARCHAR(16) NOT NULL,
  sign_date       DATE NOT NULL,
  expire_date     DATE,
  deposit         DECIMAL(12,2) DEFAULT 0,
  status          VARCHAR(16) NOT NULL DEFAULT 'NORMAL',
  contract_url    TEXT,
  remark          VARCHAR(255),
  created_at      DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at      DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS store (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  store_code    VARCHAR(16) NOT NULL UNIQUE,
  name          VARCHAR(64) NOT NULL,
  store_type    VARCHAR(16) NOT NULL,
  franchisee_id BIGINT,
  address       VARCHAR(128),
  contact_name  VARCHAR(32),
  contact_phone VARCHAR(32),
  open_date     DATE,
  is_active     TINYINT(1) DEFAULT 1,
  created_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT uk_store_name UNIQUE (franchisee_id, name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS material (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  code            VARCHAR(16) NOT NULL UNIQUE,
  name            VARCHAR(64) NOT NULL,
  spec            VARCHAR(64),
  unit            VARCHAR(16) NOT NULL,
  category        VARCHAR(32),
  base_sale_price DECIMAL(12,2) NOT NULL DEFAULT 0,
  direct_price    DECIMAL(12,2) NOT NULL DEFAULT 0,
  cost_price      DECIMAL(12,2) DEFAULT 0,
  warn_min_qty    DECIMAL(12,2) DEFAULT 0,
  stock_qty       DECIMAL(12,2),
  image_url       VARCHAR(255),
  is_active       TINYINT(1) DEFAULT 1,
  created_at      DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at      DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS material_level_price (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  material_id BIGINT NOT NULL,
  level_code  VARCHAR(16) NOT NULL,
  sale_price  DECIMAL(12,2) NOT NULL,
  created_at  DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT uk_price UNIQUE (material_id, level_code)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS sale_order (
  id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
  order_no               VARCHAR(32) NOT NULL UNIQUE,
  store_id               BIGINT NOT NULL,
  store_type_snapshot    VARCHAR(16) NOT NULL,
  franchisee_id_snapshot BIGINT,
  order_date             DATE NOT NULL,
  total_amount           DECIMAL(14,2) NOT NULL DEFAULT 0,
  status                 VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  pay_status             VARCHAR(16) NOT NULL DEFAULT 'UNPAID',
  receipt_status         VARCHAR(16) NOT NULL DEFAULT 'UNCONFIRMED',
  voucher_url            TEXT,
  remark                 VARCHAR(255),
  confirmed_at           DATETIME(3),
  paid_at                DATETIME(3),
  receipt_at             DATETIME(3),
  shipped_at             DATETIME(3),
  received_at            DATETIME(3),
  cancel_reason          VARCHAR(255),
  created_by             BIGINT NOT NULL,
  created_at             DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at             DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS sale_order_item (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  order_id     BIGINT NOT NULL,
  material_id  BIGINT NOT NULL,
  qty          DECIMAL(12,2) NOT NULL,
  price        DECIMAL(12,2) NOT NULL,
  amount       DECIMAL(14,2) NOT NULL,
  price_source VARCHAR(16) NOT NULL
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS store_stock (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  store_id    BIGINT NOT NULL,
  material_id BIGINT NOT NULL,
  current_qty DECIMAL(12,2) NOT NULL DEFAULT 0,
  updated_at  DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT uk_stock UNIQUE (store_id, material_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS stock_flow (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  store_id        BIGINT NOT NULL,
  material_id     BIGINT NOT NULL,
  flow_type       VARCHAR(16) NOT NULL,
  relate_order_id BIGINT,
  request_no      VARCHAR(64),
  qty             DECIMAL(12,2) NOT NULL,
  created_at      DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT uk_stock_flow_request UNIQUE (request_no, material_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS store_package (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  store_id         BIGINT NOT NULL,
  franchisee_id    BIGINT,
  package_name     VARCHAR(64) NOT NULL,
  duration_minutes INT NOT NULL,
  price            DECIMAL(12,2) NOT NULL DEFAULT 0,
  status           VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
  remark           VARCHAR(255),
  created_by       BIGINT,
  created_at       DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at       DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS store_package_item (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  package_id    BIGINT NOT NULL,
  store_id      BIGINT NOT NULL,
  franchisee_id BIGINT,
  material_id   BIGINT NOT NULL,
  qty           DECIMAL(12,2) NOT NULL,
  item_type     VARCHAR(16) NOT NULL DEFAULT 'FIXED',
  created_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT uk_package_material UNIQUE (package_id, material_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS store_writeoff (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  writeoff_no   VARCHAR(32) NOT NULL UNIQUE,
  store_id      BIGINT NOT NULL,
  franchisee_id BIGINT,
  package_id    BIGINT NOT NULL,
  package_name  VARCHAR(64) NOT NULL,
  package_price DECIMAL(12,2) NOT NULL DEFAULT 0,
  beautician    VARCHAR(32),
  request_no    VARCHAR(64) NOT NULL UNIQUE,
  remark        VARCHAR(255),
  created_by    BIGINT,
  created_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS store_writeoff_item (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  writeoff_id   BIGINT NOT NULL,
  store_id      BIGINT NOT NULL,
  franchisee_id BIGINT,
  material_id   BIGINT NOT NULL,
  qty           DECIMAL(12,2) NOT NULL,
  item_type     VARCHAR(16) NOT NULL,
  created_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS store_staff (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  store_id      BIGINT NOT NULL,
  franchisee_id BIGINT,
  staff_name    VARCHAR(32) NOT NULL,
  role_type     VARCHAR(16) NOT NULL DEFAULT 'BEAUTICIAN',
  phone         VARCHAR(20),
  status        VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
  created_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  UNIQUE KEY uk_store_staff_name (store_id, staff_name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS store_reimbursement (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  reimbursement_no VARCHAR(32) NOT NULL UNIQUE,
  store_id         BIGINT NOT NULL,
  franchisee_id    BIGINT,
  reimburse_month  VARCHAR(7) NOT NULL,
  item_name        VARCHAR(64) NOT NULL,
  amount           DECIMAL(12,2) NOT NULL,
  remark           VARCHAR(255),
  status           VARCHAR(16) NOT NULL DEFAULT 'PENDING',
  reject_reason    VARCHAR(255),
  reviewed_by      BIGINT,
  reviewed_at      DATETIME(3),
  created_by       BIGINT,
  created_at       DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at       DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  KEY idx_reimburse_store_month (store_id, reimburse_month),
  KEY idx_reimburse_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS store_reimbursement_voucher (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  reimbursement_id BIGINT NOT NULL,
  store_id         BIGINT NOT NULL,
  franchisee_id    BIGINT,
  file_url         VARCHAR(500) NOT NULL,
  file_name        VARCHAR(255),
  created_at       DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  KEY idx_voucher_reimbursement (reimbursement_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS audit_log (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id      BIGINT,
  username     VARCHAR(64),
  operate_type VARCHAR(32),
  content      TEXT,
  old_value    TEXT,
  new_value    TEXT,
  ip           VARCHAR(64),
  created_at   DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------- 会员卡（M5 第一步） ----------

CREATE TABLE IF NOT EXISTS card_product (
  id                      BIGINT AUTO_INCREMENT PRIMARY KEY,
  product_code            VARCHAR(16) NOT NULL UNIQUE,
  product_name            VARCHAR(64) NOT NULL,
  card_type               VARCHAR(16) NOT NULL,              -- TIMES 次卡 / SAVED_VALUE 储值卡
  face_price              DECIMAL(12,2) NOT NULL DEFAULT 0,  -- 统一售价
  base_amount             DECIMAL(12,2) NOT NULL DEFAULT 0,  -- 储值本金
  gift_amount             DECIMAL(12,2) NOT NULL DEFAULT 0,  -- 储值赠送
  total_times             INT NOT NULL DEFAULT 0,            -- 购买次数
  gift_times              INT NOT NULL DEFAULT 0,            -- 赠送次数
  valid_months            INT NOT NULL DEFAULT 12,           -- 有效期（月）
  commission_rate         DECIMAL(5,2) NOT NULL DEFAULT 0,   -- 开卡提成比例（%）
  service_commission_rate DECIMAL(5,2) NOT NULL DEFAULT 0,   -- 耗卡提成比例（%）
  status                  VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
  remark                  VARCHAR(255),
  created_at              DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at              DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS member (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  member_no     VARCHAR(20) NOT NULL UNIQUE,
  store_id      BIGINT NOT NULL,
  franchisee_id BIGINT,
  name          VARCHAR(32) NOT NULL,
  phone         VARCHAR(20) NOT NULL UNIQUE,                 -- 全品牌唯一
  gender        VARCHAR(8),
  birthday      DATE,
  source        VARCHAR(32),
  beautician    VARCHAR(32),
  remark        VARCHAR(255),
  status        VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
  created_by    BIGINT,
  created_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  KEY idx_member_store (store_id),
  KEY idx_member_phone (phone)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS member_card (
  id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
  card_no            VARCHAR(32) NOT NULL UNIQUE,
  member_id          BIGINT NOT NULL,
  member_name        VARCHAR(32),
  member_phone       VARCHAR(20),
  store_id           BIGINT NOT NULL,
  franchisee_id      BIGINT,
  product_id         BIGINT NOT NULL,
  product_name       VARCHAR(64),
  card_type          VARCHAR(16) NOT NULL,                   -- 开卡时快照
  face_price         DECIMAL(12,2) NOT NULL DEFAULT 0,
  payment_method     VARCHAR(16),                            -- CASH / WECHAT / ALIPAY / CARD
  init_amount        DECIMAL(12,2) NOT NULL DEFAULT 0,
  init_gift_amount   DECIMAL(12,2) NOT NULL DEFAULT 0,
  balance            DECIMAL(12,2) NOT NULL DEFAULT 0,
  total_times        INT NOT NULL DEFAULT 0,
  gift_times         INT NOT NULL DEFAULT 0,
  remain_times       INT NOT NULL DEFAULT 0,
  remain_gift_times  INT NOT NULL DEFAULT 0,
  status             VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',  -- ACTIVE / EXPIRED / CLOSED
  expire_date        DATE,
  opened_at          DATETIME(3) NOT NULL,
  opened_by          BIGINT,
  request_no         VARCHAR(64) NOT NULL UNIQUE,            -- 开卡幂等号
  remark             VARCHAR(255),
  created_at         DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at         DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  KEY idx_card_member (member_id),
  KEY idx_card_store (store_id),
  KEY idx_card_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS member_card_flow (
  id                     BIGINT AUTO_INCREMENT PRIMARY KEY,
  card_id                BIGINT NOT NULL,
  store_id               BIGINT NOT NULL,
  franchisee_id          BIGINT,
  flow_type              VARCHAR(16) NOT NULL,               -- OPEN 开卡 / CONSUME 耗卡
  times_change           INT NOT NULL DEFAULT 0,
  gift_times_change      INT NOT NULL DEFAULT 0,
  amount_change          DECIMAL(12,2) NOT NULL DEFAULT 0,
  balance_after          DECIMAL(12,2) NOT NULL DEFAULT 0,
  remain_times_after     INT NOT NULL DEFAULT 0,
  remain_gift_times_after INT NOT NULL DEFAULT 0,
  service_name           VARCHAR(64),
  beautician             VARCHAR(32),
  biz_no                 VARCHAR(32),
  request_no             VARCHAR(64) UNIQUE,                 -- 耗卡幂等号（开卡流水可空）
  remark                 VARCHAR(255),
  created_by             BIGINT,
  created_at             DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  KEY idx_flow_card (card_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS card_refund (
  id                BIGINT AUTO_INCREMENT PRIMARY KEY,
  refund_no         VARCHAR(32) NOT NULL UNIQUE,              -- TK + 8 位流水
  card_id           BIGINT NOT NULL,
  card_no           VARCHAR(32) NOT NULL,
  member_id         BIGINT,
  member_name       VARCHAR(32),
  member_phone      VARCHAR(32),
  store_id          BIGINT NOT NULL,
  franchisee_id     BIGINT,
  card_type         VARCHAR(16) NOT NULL,                    -- TIMES / SAVED_VALUE
  product_name      VARCHAR(64),
  face_price        DECIMAL(12,2) NOT NULL DEFAULT 0,
  remain_times      INT NOT NULL DEFAULT 0,                  -- 提交时剩余付费次数
  remain_gift_times INT NOT NULL DEFAULT 0,                  -- 提交时剩余赠送次数
  unit_price        DECIMAL(12,2) NOT NULL DEFAULT 0,        -- 次卡单次退款价快照
  balance           DECIMAL(12,2) NOT NULL DEFAULT 0,        -- 提交时储值余额
  init_gift_amount  DECIMAL(12,2) NOT NULL DEFAULT 0,        -- 赠送金额（不退）
  refund_amount     DECIMAL(12,2) NOT NULL DEFAULT 0,
  prev_status       VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',   -- 申请前卡状态，驳回后恢复
  reason            VARCHAR(255),
  status            VARCHAR(16) NOT NULL DEFAULT 'PENDING',  -- PENDING / CONFIRMED / REJECTED
  reject_reason     VARCHAR(255),
  request_no        VARCHAR(64) NOT NULL UNIQUE,
  created_by        BIGINT,
  reviewed_by       BIGINT,
  reviewed_at       DATETIME(3),
  created_at        DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at        DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  KEY idx_refund_card (card_id),
  KEY idx_refund_store (store_id),
  KEY idx_refund_status (status)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ---------- 预约排班（门店店务） ----------

CREATE TABLE IF NOT EXISTS store_business_hour (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  store_id      BIGINT NOT NULL,
  franchisee_id BIGINT,
  weekday       TINYINT NOT NULL COMMENT '1-7，周一至周日',
  open_time     TIME NOT NULL,
  close_time    TIME NOT NULL,
  closed        TINYINT NOT NULL DEFAULT 0 COMMENT '1=休息',
  created_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  UNIQUE KEY uk_store_weekday (store_id, weekday)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS store_room (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  store_id      BIGINT NOT NULL,
  franchisee_id BIGINT,
  room_name     VARCHAR(32) NOT NULL,
  room_type     VARCHAR(16) NOT NULL DEFAULT 'BED' COMMENT 'ROOM 房间 / BED 床位',
  status        VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
  sort_no       INT NOT NULL DEFAULT 0,
  created_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  UNIQUE KEY uk_store_room_name (store_id, room_name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS store_staff_schedule (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  store_id      BIGINT NOT NULL,
  franchisee_id BIGINT,
  staff_id      BIGINT NOT NULL,
  work_date     DATE NOT NULL,
  start_time    TIME NOT NULL,
  end_time      TIME NOT NULL,
  status        VARCHAR(16) NOT NULL DEFAULT 'WORK' COMMENT 'WORK 上班 / REST 休息',
  created_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at    DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  KEY idx_staff_date (staff_id, work_date),
  KEY idx_store_date (store_id, work_date)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS appointment (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  appointment_no   VARCHAR(32) NOT NULL,
  request_no       VARCHAR(64) NOT NULL,
  store_id         BIGINT NOT NULL,
  franchisee_id    BIGINT,
  member_id        BIGINT,
  customer_name    VARCHAR(32) NOT NULL,
  customer_phone   VARCHAR(20),
  package_id       BIGINT,
  package_name     VARCHAR(64) NOT NULL,
  duration_minutes INT NOT NULL,
  price            DECIMAL(12,2) NOT NULL DEFAULT 0,
  staff_id         BIGINT NOT NULL,
  staff_name       VARCHAR(32) NOT NULL,
  room_id          BIGINT,
  room_name        VARCHAR(32),
  appoint_date     DATE NOT NULL,
  start_time       TIME NOT NULL,
  end_time         TIME NOT NULL,
  status           VARCHAR(16) NOT NULL DEFAULT 'BOOKED',
  source           VARCHAR(16) NOT NULL DEFAULT 'STORE' COMMENT 'STORE/PHONE/WALK_IN',
  remark           VARCHAR(255),
  cancel_reason    VARCHAR(255),
  writeoff_id      BIGINT,
  arrived_at       DATETIME(3),
  started_at       DATETIME(3),
  completed_at     DATETIME(3),
  cancelled_at     DATETIME(3),
  created_by       BIGINT,
  created_at       DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3),
  updated_at       DATETIME(3) DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
  UNIQUE KEY uk_appointment_no (appointment_no),
  UNIQUE KEY uk_request_no (request_no),
  KEY idx_store_date (store_id, appoint_date),
  KEY idx_staff_date (staff_id, appoint_date),
  KEY idx_member (member_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
