-- Schema khởi tạo hoàn chỉnh cho hệ thống Điện máy Nhật Nam.
-- Bao gồm 43 bảng cốt lõi, ràng buộc toàn vẹn (CHECK/UNIQUE/FK), chỉ mục, trigger và dữ liệu nền.

-- ============================================================================
-- 1. TỔ CHỨC & PHÂN QUYỀN
-- ============================================================================

CREATE TABLE role (
    id   BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(30)  NOT NULL,
    name VARCHAR(100) NOT NULL,
    CONSTRAINT uk_role_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE branch (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    code       VARCHAR(20)  NOT NULL,
    name       VARCHAR(150) NOT NULL,
    address    VARCHAR(255) NULL,
    phone      VARCHAR(20)  NULL,
    active     TINYINT(1)   NOT NULL DEFAULT 1,
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_branch_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE employee (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    branch_id     BIGINT       NOT NULL,
    role_id       BIGINT       NOT NULL,
    username      VARCHAR(50)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    full_name     VARCHAR(100) NOT NULL,
    active        TINYINT(1)   NOT NULL DEFAULT 1,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_employee_username UNIQUE (username),
    CONSTRAINT fk_employee_branch FOREIGN KEY (branch_id) REFERENCES branch (id),
    CONSTRAINT fk_employee_role FOREIGN KEY (role_id) REFERENCES role (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

-- ============================================================================
-- 2. DANH MỤC SẢN PHẨM
-- ============================================================================

-- as_ci: phân biệt dấu (accent-sensitive), không phân biệt hoa thường.
CREATE TABLE category (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(100) COLLATE utf8mb4_0900_as_ci NOT NULL,
    parent_id  BIGINT       NULL,
    image_url  VARCHAR(255) NULL,
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_category_name UNIQUE (name),
    CONSTRAINT fk_category_parent FOREIGN KEY (parent_id) REFERENCES category (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE brand (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(100) COLLATE utf8mb4_0900_as_ci NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_brand_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE product (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    category_id     BIGINT        NOT NULL,
    brand_id        BIGINT        NOT NULL,
    sku             VARCHAR(50)   NOT NULL,
    name            VARCHAR(200)  NOT NULL,
    description     TEXT          NULL,
    specifications  TEXT          NULL,
    price           DECIMAL(15,2) NOT NULL,
    tracks_serial   TINYINT(1)    NOT NULL,
    serial_type     VARCHAR(10)   NULL,
    warranty_months INT           NOT NULL DEFAULT 0,
    image_url       VARCHAR(255)  NULL,
    status          VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE',
    created_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_product_sku UNIQUE (sku),
    CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES category (id),
    CONSTRAINT fk_product_brand FOREIGN KEY (brand_id) REFERENCES brand (id),
    CONSTRAINT ck_product_price CHECK (price >= 0),
    CONSTRAINT ck_product_whole_price CHECK (price = FLOOR(price)),
    CONSTRAINT ck_product_warranty CHECK (warranty_months BETWEEN 0 AND 60),
    CONSTRAINT ck_product_status CHECK (status IN ('ACTIVE', 'DISCONTINUED')),
    CONSTRAINT ck_product_serial_type CHECK (
        (tracks_serial = 1 AND serial_type IS NOT NULL AND CAST(serial_type AS BINARY) IN ('IMEI', 'GENERIC'))
        OR (tracks_serial = 0 AND serial_type IS NULL)
    ),
    INDEX idx_product_category (category_id),
    INDEX idx_product_brand (brand_id),
    INDEX idx_product_status (status),
    INDEX idx_product_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE product_image (
    id         BIGINT       NOT NULL AUTO_INCREMENT,
    product_id BIGINT       NOT NULL,
    image_url  VARCHAR(255) NOT NULL,
    sort_order INT          NOT NULL DEFAULT 0,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_product_image_product_order (product_id, sort_order, id),
    CONSTRAINT fk_product_image_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

-- ============================================================================
-- 3. NHÀ CUNG CẤP, NHẬP HÀNG, TỒN KHO & SERIAL
-- ============================================================================

CREATE TABLE supplier (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    name       VARCHAR(150) COLLATE utf8mb4_0900_as_ci NOT NULL,
    phone      VARCHAR(20)  NULL,
    address    VARCHAR(255) NULL,
    active     TINYINT(1)   NOT NULL DEFAULT 1,
    created_at DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_supplier_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE goods_receipt (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    code           VARCHAR(50)  NOT NULL,
    supplier_id    BIGINT       NOT NULL,
    branch_id      BIGINT       NOT NULL,
    status         VARCHAR(20)  NOT NULL DEFAULT 'COMPLETED',
    version        BIGINT       NOT NULL DEFAULT 0,
    complete_token VARCHAR(64)  NULL,
    completed_at   DATETIME(6)  NULL,
    completed_by   BIGINT       NULL,
    cancelled_at   DATETIME(6)  NULL,
    cancelled_by   BIGINT       NULL,
    cancel_reason  VARCHAR(500) NULL,
    updated_at     DATETIME(6)  NULL,
    updated_by     BIGINT       NULL,
    content_hash   CHAR(64)     NULL,
    note           TEXT         NULL,
    created_by     BIGINT       NOT NULL,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_goods_receipt_code UNIQUE (code),
    CONSTRAINT uk_goods_receipt_complete_token UNIQUE (complete_token),
    CONSTRAINT fk_receipt_supplier FOREIGN KEY (supplier_id) REFERENCES supplier (id),
    CONSTRAINT fk_receipt_branch FOREIGN KEY (branch_id) REFERENCES branch (id),
    CONSTRAINT fk_receipt_employee FOREIGN KEY (created_by) REFERENCES employee (id),
    CONSTRAINT fk_goods_receipt_completed_by FOREIGN KEY (completed_by) REFERENCES employee (id),
    CONSTRAINT fk_goods_receipt_cancelled_by FOREIGN KEY (cancelled_by) REFERENCES employee (id),
    CONSTRAINT fk_goods_receipt_updated_by FOREIGN KEY (updated_by) REFERENCES employee (id),
    INDEX idx_goods_receipt_status_branch_created (status, branch_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE goods_receipt_item (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    receipt_id BIGINT        NOT NULL,
    product_id BIGINT        NOT NULL,
    quantity   INT           NOT NULL,
    unit_cost  DECIMAL(15,2) NOT NULL,
    CONSTRAINT fk_receipt_item_receipt FOREIGN KEY (receipt_id) REFERENCES goods_receipt (id),
    CONSTRAINT fk_receipt_item_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT ck_receipt_item_quantity CHECK (quantity > 0),
    CONSTRAINT ck_receipt_item_cost CHECK (unit_cost >= 0),
    CONSTRAINT ck_receipt_item_whole_cost CHECK (unit_cost = FLOOR(unit_cost))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE goods_receipt_draft_serial (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    receipt_item_id BIGINT NOT NULL,
    serial_no       VARCHAR(60) COLLATE utf8mb4_0900_as_ci NOT NULL,
    CONSTRAINT uk_draft_serial_item_no UNIQUE (receipt_item_id, serial_no),
    CONSTRAINT fk_draft_serial_item FOREIGN KEY (receipt_item_id) REFERENCES goods_receipt_item (id) ON DELETE CASCADE,
    INDEX idx_draft_serial_item (receipt_item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE goods_receipt_audit_log (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    receipt_id      BIGINT       NOT NULL,
    action          VARCHAR(30)  NOT NULL,
    previous_status VARCHAR(20)  NULL,
    new_status      VARCHAR(20)  NOT NULL,
    receipt_version BIGINT       NOT NULL DEFAULT 0,
    actor_id        BIGINT       NOT NULL,
    summary         VARCHAR(500) NULL,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_receipt_audit_receipt FOREIGN KEY (receipt_id) REFERENCES goods_receipt (id),
    CONSTRAINT fk_receipt_audit_actor FOREIGN KEY (actor_id) REFERENCES employee (id),
    INDEX idx_receipt_audit_receipt_created (receipt_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE goods_receipt_attachment (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    receipt_id    BIGINT       NOT NULL,
    kind          VARCHAR(20)  NOT NULL,
    storage_key   VARCHAR(120) NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    content_type  VARCHAR(80)  NOT NULL,
    size_bytes    BIGINT       NOT NULL,
    note          VARCHAR(500) NULL,
    uploaded_by   BIGINT       NOT NULL,
    uploaded_at   DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_receipt_attachment_key UNIQUE (storage_key),
    CONSTRAINT fk_receipt_attachment_receipt FOREIGN KEY (receipt_id) REFERENCES goods_receipt (id),
    CONSTRAINT fk_receipt_attachment_uploader FOREIGN KEY (uploaded_by) REFERENCES employee (id),
    INDEX idx_receipt_attachment_receipt (receipt_id, uploaded_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE goods_receipt_signature (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    receipt_id          BIGINT       NOT NULL,
    signer_role         VARCHAR(20)  NOT NULL,
    signer_name         VARCHAR(150) NOT NULL,
    employee_id         BIGINT       NULL,
    storage_key         VARCHAR(120) NOT NULL,
    content_hash        CHAR(64)     NOT NULL,
    receipt_version     BIGINT       NOT NULL DEFAULT 0,
    signed_at           DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    invalidated_at      DATETIME(6)  NULL,
    invalidation_reason VARCHAR(255) NULL,
    CONSTRAINT uk_receipt_sig_key UNIQUE (storage_key),
    CONSTRAINT fk_receipt_sig_receipt FOREIGN KEY (receipt_id) REFERENCES goods_receipt (id),
    CONSTRAINT fk_receipt_sig_employee FOREIGN KEY (employee_id) REFERENCES employee (id),
    INDEX idx_receipt_sig_receipt_role (receipt_id, signer_role, signed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE serial_item (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    product_id     BIGINT        NOT NULL,
    branch_id      BIGINT        NOT NULL,
    receipt_id     BIGINT        NOT NULL,
    serial_no      VARCHAR(30)   NOT NULL,
    status         VARCHAR(20)   NOT NULL,
    cost_price     DECIMAL(15,2) NOT NULL,
    reserved_until DATETIME(6)   NULL,
    version        BIGINT        NOT NULL DEFAULT 0,
    created_at     DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at     DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_serial_item_serial_no UNIQUE (serial_no),
    CONSTRAINT fk_serial_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT fk_serial_branch FOREIGN KEY (branch_id) REFERENCES branch (id),
    CONSTRAINT fk_serial_receipt FOREIGN KEY (receipt_id) REFERENCES goods_receipt (id),
    CONSTRAINT ck_serial_cost CHECK (cost_price >= 0),
    CONSTRAINT ck_serial_item_whole_cost CHECK (cost_price = FLOOR(cost_price)),
    CONSTRAINT ck_serial_status CHECK (CAST(status AS BINARY) IN ('IN_STOCK', 'RESERVED', 'SOLD', 'IN_TRANSFER', 'IN_WARRANTY_REPAIR', 'DAMAGED')),
    INDEX idx_serial_branch_product_status (branch_id, product_id, status),
    INDEX idx_serial_status_reserved_until (status, reserved_until),
    INDEX idx_serial_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE serial_history (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    serial_item_id BIGINT      NOT NULL,
    from_status    VARCHAR(20) NULL,
    to_status      VARCHAR(20) NOT NULL,
    from_branch_id BIGINT      NULL,
    to_branch_id   BIGINT      NULL,
    ref_type       VARCHAR(30) NOT NULL,
    ref_id         BIGINT      NOT NULL,
    actor_type     VARCHAR(10) NOT NULL,
    actor_id       BIGINT      NULL,
    changed_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    note           TEXT        NULL,
    CONSTRAINT fk_history_serial FOREIGN KEY (serial_item_id) REFERENCES serial_item (id),
    CONSTRAINT fk_history_from_branch FOREIGN KEY (from_branch_id) REFERENCES branch (id),
    CONSTRAINT fk_history_to_branch FOREIGN KEY (to_branch_id) REFERENCES branch (id),
    CONSTRAINT ck_history_actor CHECK (
        (CAST(actor_type AS BINARY) = 'SYSTEM' AND actor_id IS NULL)
        OR (CAST(actor_type AS BINARY) IN ('EMPLOYEE', 'CUSTOMER') AND actor_id IS NOT NULL)
    ),
    INDEX idx_history_serial_changed (serial_item_id, changed_at),
    INDEX idx_report_history_branch_serial (to_branch_id, serial_item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE stock_quantity (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    branch_id    BIGINT NOT NULL,
    product_id   BIGINT NOT NULL,
    quantity     INT    NOT NULL DEFAULT 0,
    reserved_qty INT    NOT NULL DEFAULT 0,
    version      BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_stock_branch_product UNIQUE (branch_id, product_id),
    CONSTRAINT fk_stock_branch FOREIGN KEY (branch_id) REFERENCES branch (id),
    CONSTRAINT fk_stock_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT ck_stock_quantity CHECK (quantity >= 0),
    CONSTRAINT ck_stock_reserved CHECK (reserved_qty >= 0),
    CONSTRAINT ck_stock_available CHECK (reserved_qty <= quantity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE stock_movement (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    branch_id      BIGINT      NOT NULL,
    product_id     BIGINT      NOT NULL,
    delta          INT         NOT NULL,
    reserved_delta INT         NOT NULL DEFAULT 0,
    ref_type       VARCHAR(30) NOT NULL,
    ref_id         BIGINT      NOT NULL,
    actor_type     VARCHAR(10) NOT NULL,
    actor_id       BIGINT      NULL,
    created_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    note           TEXT        NULL,
    CONSTRAINT fk_movement_branch FOREIGN KEY (branch_id) REFERENCES branch (id),
    CONSTRAINT fk_movement_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT ck_movement_actor CHECK (
        (CAST(actor_type AS BINARY) = 'SYSTEM' AND actor_id IS NULL)
        OR (CAST(actor_type AS BINARY) IN ('EMPLOYEE', 'CUSTOMER') AND actor_id IS NOT NULL)
    ),
    CONSTRAINT ck_movement_delta CHECK (delta <> 0 OR reserved_delta <> 0),
    INDEX idx_movement_branch_product_created (branch_id, product_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

-- ============================================================================
-- 4. KHUYẾN MÃI & BANNER
-- ============================================================================

CREATE TABLE voucher (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    code                VARCHAR(40)   NOT NULL,
    name                VARCHAR(120)  NOT NULL,
    description         VARCHAR(255)  NULL,
    discount_type       VARCHAR(20)   NOT NULL,
    discount_value      DECIMAL(15,2) NOT NULL,
    max_discount_amount DECIMAL(15,2) NULL,
    min_order_amount    DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    usage_limit         INT           NOT NULL DEFAULT 100,
    used_count          INT           NOT NULL DEFAULT 0,
    starts_at           DATETIME      NOT NULL,
    ends_at             DATETIME      NOT NULL,
    status              VARCHAR(24)   NOT NULL DEFAULT 'PENDING_APPROVAL',
    created_by_id       BIGINT        NOT NULL,
    approved_by_id      BIGINT        NULL,
    approved_at         DATETIME      NULL,
    rejection_reason    VARCHAR(255)  NULL,
    created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    version             BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uk_voucher_code UNIQUE (code),
    CONSTRAINT fk_voucher_created_by FOREIGN KEY (created_by_id) REFERENCES employee (id),
    CONSTRAINT fk_voucher_approved_by FOREIGN KEY (approved_by_id) REFERENCES employee (id),
    INDEX idx_voucher_status_time (status, starts_at, ends_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE promotion_campaign (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    code             VARCHAR(40)   NOT NULL,
    name             VARCHAR(140)  NOT NULL,
    placement        VARCHAR(24)   NOT NULL DEFAULT 'FLASH_SALE',
    product_id       BIGINT        NOT NULL,
    sale_price       DECIMAL(15,2) NOT NULL,
    quota_limit      INT           NOT NULL DEFAULT 50,
    used_count       INT           NOT NULL DEFAULT 0,
    starts_at        DATETIME      NOT NULL,
    ends_at          DATETIME      NOT NULL,
    status           VARCHAR(24)   NOT NULL DEFAULT 'PENDING_APPROVAL',
    created_by_id    BIGINT        NOT NULL,
    approved_by_id   BIGINT        NULL,
    approved_at      DATETIME      NULL,
    rejection_reason VARCHAR(255)  NULL,
    created_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_campaign_code UNIQUE (code),
    CONSTRAINT fk_campaign_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT fk_campaign_created_by FOREIGN KEY (created_by_id) REFERENCES employee (id),
    CONSTRAINT fk_campaign_approved_by FOREIGN KEY (approved_by_id) REFERENCES employee (id),
    INDEX idx_campaign_status_time (status, starts_at, ends_at),
    INDEX idx_campaign_product (product_id, status),
    INDEX idx_campaign_placement_live (placement, status, starts_at, ends_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE hero_banner (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    badge_text VARCHAR(80)  NOT NULL,
    title      VARCHAR(140) NOT NULL,
    subtitle   VARCHAR(240) NULL,
    cta_label  VARCHAR(50)  NOT NULL DEFAULT 'Săn deal ngay',
    cta_url    VARCHAR(255) NOT NULL DEFAULT '#khuyen-mai-online',
    image_url  VARCHAR(255) NOT NULL,
    sort_order INT          NOT NULL DEFAULT 1,
    active     TINYINT(1)   NOT NULL DEFAULT 1,
    created_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_hero_banner_active_sort (active, sort_order, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- 5. KHÁCH HÀNG
-- ============================================================================

CREATE TABLE customer (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    email         VARCHAR(254) COLLATE utf8mb4_0900_as_ci NOT NULL,
    phone         VARCHAR(10) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    full_name     VARCHAR(100) NOT NULL,
    address       VARCHAR(255) NULL,
    active        TINYINT(1)   NOT NULL DEFAULT 1,
    created_at    DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_customer_email UNIQUE (email),
    CONSTRAINT uk_customer_phone UNIQUE (phone),
    CONSTRAINT ck_customer_lower_email CHECK (CAST(email AS BINARY) = CAST(LOWER(email) AS BINARY)),
    CONSTRAINT ck_customer_phone CHECK (REGEXP_LIKE(phone, '^0[35789][0-9]{8}$'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE customer_password_reset_token (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT      NOT NULL,
    token_hash  VARCHAR(64) NOT NULL,
    expires_at  DATETIME    NOT NULL,
    used_at     DATETIME    NULL,
    created_at  DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cprt_customer FOREIGN KEY (customer_id) REFERENCES customer (id),
    CONSTRAINT uk_cprt_token_hash UNIQUE (token_hash),
    INDEX idx_cprt_customer_active (customer_id, used_at, expires_at),
    INDEX idx_cprt_expires_at (expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- 6. ĐƠN HÀNG & THANH TOÁN TRỰC TUYẾN
-- ============================================================================

CREATE TABLE order_placement_guard (
    place_token VARCHAR(36) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE orders (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    code             VARCHAR(50) NOT NULL UNIQUE,
    place_token      VARCHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    request_hash     VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    customer_id      BIGINT        NOT NULL,
    branch_id        BIGINT        NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    delivery_type    VARCHAR(10)   NOT NULL,
    payment_method   VARCHAR(15)   NOT NULL,
    receiver_name    VARCHAR(100)  NOT NULL,
    receiver_phone   VARCHAR(10)   NOT NULL,
    delivery_address VARCHAR(255)  NULL,
    note             VARCHAR(255)  NULL,
    voucher_code     VARCHAR(40)   NULL,
    subtotal         DECIMAL(15,2) NOT NULL,
    discount_amount  DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    total_amount     DECIMAL(15,2) NOT NULL,
    expires_at       DATETIME(6)   NULL,
    version          BIGINT        NOT NULL DEFAULT 0,
    created_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    cancelled_reason VARCHAR(255)  NULL,
    shipping_carrier VARCHAR(60)   NULL,
    tracking_code    VARCHAR(60)   NULL,
    shipped_at       DATETIME(6)   NULL,
    CONSTRAINT fk_order_customer FOREIGN KEY (customer_id) REFERENCES customer (id),
    CONSTRAINT fk_order_branch FOREIGN KEY (branch_id) REFERENCES branch (id),
    CONSTRAINT ck_order_status CHECK (CAST(status AS BINARY) IN ('PENDING_PAYMENT', 'PLACED', 'CONFIRMED', 'SHIPPING', 'READY_FOR_PICKUP', 'COMPLETED', 'CANCELLED', 'EXPIRED')),
    CONSTRAINT ck_order_delivery_payment CHECK (
        (CAST(delivery_type AS BINARY) = 'PICKUP' AND CAST(payment_method AS BINARY) IN ('PAY_AT_STORE', 'ONLINE')) OR
        (CAST(delivery_type AS BINARY) = 'DELIVERY' AND CAST(payment_method AS BINARY) IN ('COD', 'ONLINE'))
    ),
    CONSTRAINT ck_order_address CHECK (delivery_type <> 'DELIVERY' OR (delivery_address IS NOT NULL AND CHAR_LENGTH(TRIM(delivery_address)) > 0)),
    CONSTRAINT ck_order_money CHECK (
        subtotal > 0
        AND discount_amount >= 0
        AND discount_amount < subtotal
        AND total_amount = subtotal - discount_amount
        AND subtotal = FLOOR(subtotal)
        AND discount_amount = FLOOR(discount_amount)
        AND total_amount = FLOOR(total_amount)
    ),
    INDEX idx_order_customer_created (customer_id, created_at),
    INDEX idx_order_branch_status (branch_id, status),
    INDEX idx_order_status_expires (status, expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE order_item (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id   BIGINT        NOT NULL,
    product_id BIGINT        NOT NULL,
    quantity   INT           NOT NULL,
    unit_price DECIMAL(15,2) NOT NULL,
    line_total DECIMAL(15,2) NOT NULL,
    CONSTRAINT fk_order_item_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_order_item_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT uk_order_item_product UNIQUE (order_id, product_id),
    CONSTRAINT ck_order_item_quantity CHECK (quantity BETWEEN 1 AND 20),
    CONSTRAINT ck_order_item_money CHECK (unit_price >= 0 AND unit_price = FLOOR(unit_price) AND line_total = unit_price * quantity AND line_total = FLOOR(line_total))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE order_item_serial (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_item_id    BIGINT      NOT NULL,
    serial_item_id   BIGINT      NOT NULL,
    released_at      DATETIME(6) NULL,
    active_serial_id BIGINT GENERATED ALWAYS AS (CASE WHEN released_at IS NULL THEN serial_item_id ELSE NULL END) STORED,
    CONSTRAINT uk_order_active_serial UNIQUE (active_serial_id),
    CONSTRAINT uk_order_item_serial UNIQUE (order_item_id, serial_item_id),
    CONSTRAINT fk_order_serial_item FOREIGN KEY (order_item_id) REFERENCES order_item (id),
    CONSTRAINT fk_order_serial_serial FOREIGN KEY (serial_item_id) REFERENCES serial_item (id),
    INDEX idx_order_serial_serial (serial_item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE order_status_history (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id    BIGINT       NOT NULL,
    from_status VARCHAR(20)  NULL,
    to_status   VARCHAR(20)  NOT NULL,
    actor_type  VARCHAR(10)  NOT NULL,
    actor_id    BIGINT       NULL,
    note        VARCHAR(255) NULL,
    changed_at  DATETIME(6)  NOT NULL,
    CONSTRAINT fk_order_history_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT ck_order_history_actor CHECK (
        (CAST(actor_type AS BINARY) = 'SYSTEM' AND actor_id IS NULL)
        OR (CAST(actor_type AS BINARY) IN ('CUSTOMER', 'EMPLOYEE') AND actor_id IS NOT NULL)
    ),
    INDEX idx_order_history_order_changed (order_id, changed_at, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE order_payment (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id        BIGINT        NOT NULL UNIQUE,
    amount          DECIMAL(15,2) NOT NULL,
    method          VARCHAR(15)   NOT NULL,
    provider        VARCHAR(24)   NOT NULL DEFAULT 'SIMULATED',
    provider_txn_no VARCHAR(64)   NULL,
    status          VARCHAR(10)   NOT NULL,
    paid_at         DATETIME(6)   NOT NULL,
    refunded_at     DATETIME(6)   NULL,
    refund_reason   VARCHAR(255)  NULL,
    refund_status   VARCHAR(32)   NULL,
    CONSTRAINT fk_order_payment_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT ck_order_payment_money CHECK (amount > 0 AND amount = FLOOR(amount)),
    CONSTRAINT ck_order_payment_method CHECK (CAST(method AS BINARY) = 'ONLINE'),
    CONSTRAINT ck_order_payment_state CHECK (
        (CAST(status AS BINARY) = 'PAID' AND refunded_at IS NULL AND refund_reason IS NULL)
        OR (CAST(status AS BINARY) = 'REFUNDED' AND refunded_at IS NOT NULL AND refund_reason IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE payment_attempt (
    id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id           BIGINT        NOT NULL,
    provider           VARCHAR(24)   NOT NULL,
    txn_ref            VARCHAR(64)   NOT NULL,
    amount             DECIMAL(15,2) NOT NULL,
    currency           VARCHAR(8)    NOT NULL DEFAULT 'VND',
    status             VARCHAR(32)   NOT NULL,
    response_code      VARCHAR(16)   NULL,
    transaction_status VARCHAR(16)   NULL,
    provider_txn_no    VARCHAR(64)   NULL,
    bank_code          VARCHAR(32)   NULL,
    pay_date           VARCHAR(20)   NULL,
    vnp_create_date    VARCHAR(20)   NULL,
    failure_reason     VARCHAR(255)  NULL,
    expires_at         DATETIME      NOT NULL,
    created_at         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at         DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    completed_at       DATETIME      NULL,
    CONSTRAINT uk_payment_attempt_txn_ref UNIQUE (txn_ref),
    CONSTRAINT fk_payment_attempt_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT ck_payment_attempt_amount CHECK (amount > 0),
    CONSTRAINT ck_payment_attempt_status CHECK (status IN (
        'INITIATED', 'SUCCEEDED', 'FAILED', 'EXPIRED',
        'LATE_PAID_REVIEW', 'DUPLICATE_PAID_REVIEW', 'RESOLVED'
    )),
    INDEX idx_payment_attempt_order_created (order_id, created_at),
    INDEX idx_payment_attempt_status (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- 7. HÓA ĐƠN, THANH TOÁN, TRẢ HÀNG & TRẢ GÓP
-- ============================================================================

CREATE TABLE invoice (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    code            VARCHAR(50) NOT NULL,
    checkout_token  VARCHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    request_hash    CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    branch_id       BIGINT        NOT NULL,
    cashier_id      BIGINT        NOT NULL,
    order_id        BIGINT        NULL,
    customer_name   VARCHAR(100)  NULL,
    customer_phone  VARCHAR(20)   NULL,
    subtotal        DECIMAL(15,2) NOT NULL,
    discount_amount DECIMAL(15,2) NOT NULL DEFAULT 0,
    total_amount    DECIMAL(15,2) NOT NULL,
    status          VARCHAR(20)   NOT NULL DEFAULT 'COMPLETED',
    note            TEXT          NULL,
    created_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_invoice_code UNIQUE (code),
    CONSTRAINT uk_invoice_checkout_token UNIQUE (checkout_token),
    CONSTRAINT uk_invoice_order UNIQUE (order_id),
    CONSTRAINT fk_invoice_branch FOREIGN KEY (branch_id) REFERENCES branch (id),
    CONSTRAINT fk_invoice_cashier FOREIGN KEY (cashier_id) REFERENCES employee (id),
    CONSTRAINT fk_invoice_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT ck_invoice_discount CHECK (discount_amount >= 0 AND discount_amount < subtotal),
    CONSTRAINT ck_invoice_total CHECK (total_amount > 0 AND total_amount = subtotal - discount_amount),
    CONSTRAINT ck_invoice_whole_money CHECK (subtotal = FLOOR(subtotal) AND discount_amount = FLOOR(discount_amount) AND total_amount = FLOOR(total_amount)),
    CONSTRAINT ck_invoice_status CHECK (CAST(status AS BINARY) IN ('COMPLETED', 'CANCELLED')),
    INDEX idx_invoice_branch_created (branch_id, created_at),
    INDEX idx_invoice_customer_phone (customer_phone),
    INDEX idx_report_invoice_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE invoice_item (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_id       BIGINT        NOT NULL,
    product_id       BIGINT        NOT NULL,
    serial_item_id   BIGINT        NULL,
    quantity         INT           NOT NULL,
    unit_price       DECIMAL(15,2) NOT NULL,
    line_total       DECIMAL(15,2) NOT NULL,
    unit_cost        DECIMAL(15,2) NULL,
    returned         TINYINT(1)    NOT NULL DEFAULT 0,
    active_serial_id BIGINT GENERATED ALWAYS AS (CASE WHEN returned = 0 THEN serial_item_id ELSE NULL END) STORED,
    warranty_months  INT           NULL DEFAULT NULL,
    CONSTRAINT fk_invoice_item_invoice FOREIGN KEY (invoice_id) REFERENCES invoice (id),
    CONSTRAINT fk_invoice_item_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT fk_invoice_item_serial FOREIGN KEY (serial_item_id) REFERENCES serial_item (id),
    CONSTRAINT uk_invoice_item_active_serial UNIQUE (active_serial_id),
    CONSTRAINT ck_invoice_item_quantity CHECK (quantity > 0 AND (serial_item_id IS NULL OR quantity = 1)),
    CONSTRAINT ck_invoice_item_total CHECK (unit_price >= 0 AND line_total = unit_price * quantity),
    CONSTRAINT ck_invoice_item_whole_money CHECK (unit_price = FLOOR(unit_price) AND line_total = FLOOR(line_total)),
    CONSTRAINT ck_invoice_item_warranty_months CHECK (warranty_months IS NULL OR warranty_months >= 0),
    INDEX idx_invoice_item_invoice (invoice_id),
    INDEX idx_invoice_item_serial (serial_item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

DELIMITER $$
CREATE TRIGGER trg_invoice_item_warranty_insert
BEFORE INSERT ON invoice_item FOR EACH ROW
BEGIN
    IF NEW.warranty_months IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'New invoice item requires warranty_months snapshot';
    END IF;
END$$

CREATE TRIGGER trg_invoice_item_warranty_update
BEFORE UPDATE ON invoice_item FOR EACH ROW
BEGIN
    IF NOT (NEW.warranty_months <=> OLD.warranty_months) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invoice warranty snapshot is immutable';
    END IF;
END$$
DELIMITER ;

CREATE TABLE payment (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_id     BIGINT        NOT NULL,
    method         VARCHAR(10)   NOT NULL,
    amount         DECIMAL(15,2) NOT NULL,
    cash_received  DECIMAL(15,2) NULL,
    change_given   DECIMAL(15,2) NULL,
    reference_code VARCHAR(100)  NULL,
    paid_at        DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_payment_invoice FOREIGN KEY (invoice_id) REFERENCES invoice (id),
    CONSTRAINT ck_payment_amount CHECK (amount > 0),
    CONSTRAINT ck_payment_method CHECK (CAST(method AS BINARY) IN ('CASH', 'CARD', 'TRANSFER', 'ONLINE')),
    CONSTRAINT ck_payment_cash CHECK (
        (CAST(method AS BINARY) = 'CASH' AND cash_received IS NOT NULL AND change_given IS NOT NULL
            AND cash_received >= amount AND change_given = cash_received - amount)
        OR (CAST(method AS BINARY) IN ('CARD', 'TRANSFER', 'ONLINE') AND cash_received IS NULL AND change_given IS NULL)
    ),
    CONSTRAINT ck_payment_whole_money CHECK (
        amount = FLOOR(amount)
        AND (cash_received IS NULL OR cash_received = FLOOR(cash_received))
        AND (change_given IS NULL OR change_given = FLOOR(change_given))
    ),
    INDEX idx_payment_invoice (invoice_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE sales_return (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    code         VARCHAR(50)   NOT NULL,
    invoice_id   BIGINT        NOT NULL,
    branch_id    BIGINT        NOT NULL,
    type         VARCHAR(20)   NOT NULL,
    reason       VARCHAR(255)  NOT NULL,
    refund_total DECIMAL(15,2) NOT NULL,
    actor_type   VARCHAR(10)   NOT NULL,
    actor_id     BIGINT        NULL,
    created_at   DATETIME(6)   NOT NULL,
    CONSTRAINT uk_sales_return_code UNIQUE (code),
    CONSTRAINT fk_return_invoice FOREIGN KEY (invoice_id) REFERENCES invoice (id),
    CONSTRAINT fk_return_branch FOREIGN KEY (branch_id) REFERENCES branch (id),
    CONSTRAINT ck_return_actor CHECK (
        (actor_type = 'SYSTEM' AND actor_id IS NULL)
        OR (actor_type IN ('EMPLOYEE', 'CUSTOMER') AND actor_id IS NOT NULL)
    ),
    CONSTRAINT ck_return_type CHECK (CAST(type AS BINARY) IN ('FULL_CANCEL', 'PARTIAL_RETURN')),
    CONSTRAINT ck_return_reason CHECK (CHAR_LENGTH(TRIM(reason)) > 0),
    CONSTRAINT ck_return_total CHECK (refund_total >= 0),
    CONSTRAINT ck_sales_return_whole CHECK (refund_total = FLOOR(refund_total)),
    INDEX idx_return_branch_created (branch_id, created_at),
    INDEX idx_return_invoice (invoice_id),
    INDEX idx_report_return_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE sales_return_item (
    id                   BIGINT AUTO_INCREMENT PRIMARY KEY,
    return_id            BIGINT        NOT NULL,
    invoice_item_id      BIGINT        NOT NULL,
    serial_item_id       BIGINT        NULL,
    quantity             INT           NOT NULL,
    refund_amount        DECIMAL(15,2) NOT NULL,
    returned_serial_line BIGINT GENERATED ALWAYS AS (CASE WHEN serial_item_id IS NOT NULL THEN invoice_item_id ELSE NULL END) STORED,
    CONSTRAINT fk_return_item_return FOREIGN KEY (return_id) REFERENCES sales_return (id),
    CONSTRAINT fk_return_item_invoice_item FOREIGN KEY (invoice_item_id) REFERENCES invoice_item (id),
    CONSTRAINT fk_return_item_serial FOREIGN KEY (serial_item_id) REFERENCES serial_item (id),
    CONSTRAINT uk_return_serial_line UNIQUE (returned_serial_line),
    CONSTRAINT uk_return_item_line UNIQUE (return_id, invoice_item_id),
    CONSTRAINT ck_return_item_quantity CHECK (quantity > 0 AND (serial_item_id IS NULL OR quantity = 1)),
    CONSTRAINT ck_return_item_amount CHECK (refund_amount >= 0),
    CONSTRAINT ck_return_item_whole CHECK (refund_amount = FLOOR(refund_amount)),
    INDEX idx_return_item_invoice_item (invoice_item_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE payment_refund (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    return_id  BIGINT        NOT NULL,
    payment_id BIGINT        NOT NULL,
    amount     DECIMAL(15,2) NOT NULL,
    created_at DATETIME(6)   NOT NULL,
    CONSTRAINT fk_refund_return FOREIGN KEY (return_id) REFERENCES sales_return (id),
    CONSTRAINT fk_refund_payment FOREIGN KEY (payment_id) REFERENCES payment (id),
    CONSTRAINT uk_refund_return_payment UNIQUE (return_id, payment_id),
    CONSTRAINT ck_refund_amount CHECK (amount > 0),
    CONSTRAINT ck_payment_refund_whole CHECK (amount = FLOOR(amount)),
    INDEX idx_refund_payment (payment_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE installment_plan (
    id                    BIGINT AUTO_INCREMENT PRIMARY KEY,
    code                  VARCHAR(32)   NOT NULL,
    name                  VARCHAR(120)  NOT NULL,
    provider_name         VARCHAR(80)   NOT NULL,
    term_months           INT           NOT NULL,
    min_order_amount      DECIMAL(15,2) NOT NULL DEFAULT 3000000.00,
    down_payment_percent  DECIMAL(5,2)  NOT NULL DEFAULT 20.00,
    monthly_interest_rate DECIMAL(5,3)  NOT NULL DEFAULT 0.000,
    active                TINYINT(1)    NOT NULL DEFAULT 1,
    CONSTRAINT uk_installment_plan_code UNIQUE (code),
    CONSTRAINT ck_installment_term CHECK (term_months IN (3, 6, 9, 12, 18, 24)),
    CONSTRAINT ck_installment_down_pct CHECK (down_payment_percent >= 0 AND down_payment_percent <= 80),
    CONSTRAINT ck_installment_rate CHECK (monthly_interest_rate >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE installment_contract (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    contract_code       VARCHAR(40)   NOT NULL,
    invoice_id          BIGINT        NULL,
    order_id            BIGINT        NULL,
    branch_id           BIGINT        NOT NULL,
    plan_id             BIGINT        NOT NULL,
    customer_name       VARCHAR(120)  NOT NULL,
    customer_phone      VARCHAR(20)   NOT NULL,
    id_card_last4       VARCHAR(8)    NULL,
    principal_amount    DECIMAL(15,2) NOT NULL,
    down_payment_amount DECIMAL(15,2) NOT NULL,
    financed_amount     DECIMAL(15,2) NOT NULL,
    total_interest      DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    total_payable       DECIMAL(15,2) NOT NULL,
    paid_amount         DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    term_months         INT           NOT NULL,
    monthly_amount      DECIMAL(15,2) NOT NULL,
    status              VARCHAR(24)   NOT NULL,
    note                VARCHAR(255)  NULL,
    created_by          BIGINT        NOT NULL,
    approved_by         BIGINT        NULL,
    created_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at         DATETIME      NULL,
    updated_at          DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uk_installment_contract_code UNIQUE (contract_code),
    CONSTRAINT uk_installment_invoice UNIQUE (invoice_id),
    CONSTRAINT uk_installment_order UNIQUE (order_id),
    CONSTRAINT fk_inst_contract_invoice FOREIGN KEY (invoice_id) REFERENCES invoice (id),
    CONSTRAINT fk_inst_contract_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_inst_contract_branch FOREIGN KEY (branch_id) REFERENCES branch (id),
    CONSTRAINT fk_inst_contract_plan FOREIGN KEY (plan_id) REFERENCES installment_plan (id),
    CONSTRAINT fk_inst_contract_created_by FOREIGN KEY (created_by) REFERENCES employee (id),
    CONSTRAINT fk_inst_contract_approved_by FOREIGN KEY (approved_by) REFERENCES employee (id),
    CONSTRAINT ck_inst_contract_status CHECK (status IN ('PENDING_APPROVAL', 'ACTIVE', 'PAID_OFF', 'REJECTED', 'CANCELLED')),
    CONSTRAINT ck_inst_contract_money CHECK (principal_amount > 0 AND down_payment_amount >= 0 AND financed_amount > 0 AND total_payable >= financed_amount),
    INDEX idx_inst_contract_branch_status (branch_id, status),
    INDEX idx_inst_contract_phone (customer_phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE installment_schedule (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    contract_id    BIGINT        NOT NULL,
    installment_no INT           NOT NULL,
    due_date       DATE          NOT NULL,
    due_amount     DECIMAL(15,2) NOT NULL,
    paid_amount    DECIMAL(15,2) NOT NULL DEFAULT 0.00,
    status         VARCHAR(16)   NOT NULL,
    payment_method VARCHAR(16)   NULL,
    payment_ref    VARCHAR(100)  NULL,
    paid_at        DATETIME(6)   NULL,
    collected_by   BIGINT        NULL,
    CONSTRAINT uk_inst_schedule_no UNIQUE (contract_id, installment_no),
    CONSTRAINT fk_inst_schedule_contract FOREIGN KEY (contract_id) REFERENCES installment_contract (id),
    CONSTRAINT fk_inst_schedule_collector FOREIGN KEY (collected_by) REFERENCES employee (id),
    CONSTRAINT ck_inst_schedule_status CHECK (status IN ('PENDING', 'PAID', 'OVERDUE')),
    CONSTRAINT ck_inst_schedule_amount CHECK (due_amount > 0 AND paid_amount >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- 8. BẢO HÀNH
-- ============================================================================

CREATE TABLE warranty (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    invoice_item_id BIGINT       NOT NULL,
    serial_item_id  BIGINT       NOT NULL,
    customer_name   VARCHAR(100) NULL,
    customer_phone  VARCHAR(20)  NOT NULL,
    start_date      DATE         NOT NULL,
    end_date        DATE         NOT NULL,
    status          VARCHAR(10)  NOT NULL DEFAULT 'ACTIVE',
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    active_marker   TINYINT GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN 1 ELSE NULL END) STORED,
    CONSTRAINT uk_warranty_invoice_item UNIQUE (invoice_item_id),
    CONSTRAINT uk_warranty_active_serial UNIQUE (serial_item_id, active_marker),
    CONSTRAINT fk_warranty_invoice_item FOREIGN KEY (invoice_item_id) REFERENCES invoice_item (id),
    CONSTRAINT fk_warranty_serial FOREIGN KEY (serial_item_id) REFERENCES serial_item (id),
    CONSTRAINT ck_warranty_dates CHECK (end_date > start_date),
    CONSTRAINT ck_warranty_status CHECK (CAST(status AS BINARY) IN ('ACTIVE', 'VOIDED')),
    INDEX idx_warranty_serial (serial_item_id),
    INDEX idx_warranty_customer_phone (customer_phone)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE warranty_ticket (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    code              VARCHAR(40)   NOT NULL UNIQUE,
    warranty_id       BIGINT        NOT NULL,
    serial_item_id    BIGINT        NOT NULL,
    branch_id         BIGINT        NOT NULL,
    status            VARCHAR(20)   NOT NULL,
    issue_description VARCHAR(1000) NOT NULL,
    out_of_warranty   TINYINT(1)    NOT NULL DEFAULT 0,
    override_reason   VARCHAR(1000) NULL,
    diagnosis         VARCHAR(1000) NULL,
    resolution        VARCHAR(1000) NULL,
    reject_reason     VARCHAR(1000) NULL,
    actor_type        VARCHAR(10)   NOT NULL,
    actor_id          BIGINT        NULL,
    received_at       DATETIME(6)   NOT NULL,
    completed_at      DATETIME(6)   NULL,
    returned_at       DATETIME(6)   NULL,
    version           BIGINT        NOT NULL DEFAULT 0,
    is_open           TINYINT GENERATED ALWAYS AS (CASE WHEN status IN ('RETURNED', 'CANCELLED') THEN NULL ELSE 1 END) STORED,
    CONSTRAINT uk_ticket_open_serial UNIQUE (serial_item_id, is_open),
    CONSTRAINT fk_ticket_warranty FOREIGN KEY (warranty_id) REFERENCES warranty (id),
    CONSTRAINT fk_ticket_serial FOREIGN KEY (serial_item_id) REFERENCES serial_item (id),
    CONSTRAINT fk_ticket_branch FOREIGN KEY (branch_id) REFERENCES branch (id),
    CONSTRAINT ck_ticket_status CHECK (CAST(status AS BINARY) IN ('RECEIVED', 'IN_REPAIR', 'COMPLETED', 'REJECTED', 'RETURNED', 'CANCELLED')),
    CONSTRAINT ck_ticket_override CHECK (out_of_warranty = 0 OR (override_reason IS NOT NULL AND CHAR_LENGTH(TRIM(override_reason)) > 0)),
    CONSTRAINT ck_ticket_issue CHECK (CHAR_LENGTH(TRIM(issue_description)) > 0),
    CONSTRAINT ck_ticket_actor CHECK (
        (actor_type = 'SYSTEM' AND actor_id IS NULL)
        OR (actor_type IN ('EMPLOYEE', 'CUSTOMER') AND actor_id IS NOT NULL)
    ),
    INDEX idx_ticket_serial (serial_item_id),
    INDEX idx_ticket_branch_status (branch_id, status),
    INDEX idx_ticket_warranty (warranty_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE warranty_ticket_history (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    ticket_id   BIGINT        NOT NULL,
    from_status VARCHAR(20)   NULL,
    to_status   VARCHAR(20)   NOT NULL,
    actor_type  VARCHAR(10)   NOT NULL,
    actor_id    BIGINT        NULL,
    note        VARCHAR(1000) NULL,
    changed_at  DATETIME(6)   NOT NULL,
    CONSTRAINT fk_ticket_history_ticket FOREIGN KEY (ticket_id) REFERENCES warranty_ticket (id),
    CONSTRAINT ck_ticket_history_actor CHECK (
        (actor_type = 'SYSTEM' AND actor_id IS NULL)
        OR (actor_type IN ('EMPLOYEE', 'CUSTOMER') AND actor_id IS NOT NULL)
    ),
    INDEX idx_ticket_history_time (ticket_id, changed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

CREATE TABLE warranty_ticket_image (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    ticket_id   BIGINT       NOT NULL,
    image_url   VARCHAR(255) NOT NULL,
    caption     VARCHAR(150) NULL,
    uploaded_by BIGINT       NULL,
    created_at  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_wti_ticket (ticket_id, id),
    CONSTRAINT fk_wti_ticket FOREIGN KEY (ticket_id) REFERENCES warranty_ticket (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_as_ci;

-- ============================================================================
-- 9. DỮ LIỆU NỀN BẮT BUỘC
-- ============================================================================

INSERT INTO role (code, name) VALUES
    ('ADMIN', 'Quản trị hệ thống');

INSERT INTO branch (code, name, address, phone)
VALUES ('HQ', 'Trụ sở chính', 'Hà Nội', '0900000000');

INSERT INTO category (name) VALUES
    ('Điện thoại'), ('Laptop'), ('Tivi'), ('Tủ lạnh'), ('Máy giặt'), ('Phụ kiện');

INSERT INTO brand (name) VALUES
    ('Apple'), ('Samsung'), ('Sony'), ('LG'), ('Dell');

INSERT INTO hero_banner (badge_text, title, subtitle, cta_label, cta_url, image_url, sort_order, active) VALUES
    ('SIÊU SALE LỄ HỘI · GIẢM TỚI 50%++', 'ĐẠI TIỆC ĐIỆN MÁY SĂN DEAL GIÁ SỐC', 'Khung giờ vàng Flash Sale mỗi ngày · Giao lắp nhanh 2H · Bảo hành điện tử Serial/IMEI', 'Săn deal ngay', '#khuyen-mai-online', '/images/banners/hero-festive-sale.jpg', 1, 1),
    ('ĐIỆN LẠNH CHÍNH HÃNG · TRẢ GÓP 0%', 'TỦ LẠNH & MÁY GIẶT INVERTER ĐẲNG CẤP', 'Tiết kiệm điện đến 60% · Miễn phí giao lắp tận nhà · Đổi trả minh bạch 7 ngày', 'Khám phá ngay', '#deal-dep-co-han', '/images/banners/hero-appliances-vip.jpg', 2, 1),
    ('TUẦN LỄ CÔNG NGHỆ FLAGSHIP', 'IPHONE & LAPTOP CHÍNH HÃNG ƯU ĐÃI ĐỘC QUYỀN', 'Hàng nguyên seal chính hãng 100% · Nhập mã NHATNAM500K giảm ngay 500.000đ', 'Mua ngay hôm nay', '/products?keyword=iPhone', '/images/banners/hero-tech-flagship.jpg', 3, 1);

INSERT INTO installment_plan (code, name, provider_name, term_months, min_order_amount, down_payment_percent, monthly_interest_rate, active) VALUES
    ('TG-0-3M',  'Trả góp 0% kỳ hạn 3 tháng (Thẻ tín dụng)', 'Liên kết Thẻ tín dụng 0%', 3,  3000000.00,  0.00, 0.000, 1),
    ('TG-0-6M',  'Trả góp 0% kỳ hạn 6 tháng (Trả trước 20%)', 'HD Saison / Home Credit', 6,  3000000.00, 20.00, 0.000, 1),
    ('TG-0-12M', 'Trả góp 0% kỳ hạn 12 tháng (Trả trước 30%)', 'HD Saison / FE Credit',  12, 5000000.00, 30.00, 0.000, 1);
