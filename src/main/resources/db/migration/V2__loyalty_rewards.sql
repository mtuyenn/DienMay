-- Điểm thành viên: 1.000đ sau giảm giá = 1 điểm, chỉ cộng khi hoàn tất đơn.
CREATE TABLE loyalty_entry (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    invoice_id BIGINT NULL,
    kind VARCHAR(20) NOT NULL,
    source_id BIGINT NOT NULL,
    points BIGINT NOT NULL,
    description VARCHAR(255) NOT NULL,
    created_at DATETIME NOT NULL,
    CONSTRAINT fk_loyalty_customer FOREIGN KEY (customer_id) REFERENCES customer(id) ON DELETE CASCADE,
    CONSTRAINT uq_loyalty_source UNIQUE (customer_id, kind, source_id),
    INDEX idx_loyalty_invoice (invoice_id),
    INDEX idx_loyalty_customer_history (customer_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE loyalty_reward (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(255) NOT NULL,
    icon VARCHAR(40) NOT NULL,
    points_cost BIGINT NOT NULL,
    reference_value DECIMAL(15,2) NOT NULL,
    stock INT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_reward_cost CHECK (points_cost > 0),
    CONSTRAINT ck_reward_stock CHECK (stock >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE loyalty_redemption (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id BIGINT NOT NULL,
    reward_id BIGINT NOT NULL,
    request_token VARCHAR(36) NOT NULL,
    reward_name VARCHAR(100) NOT NULL,
    points_cost BIGINT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at DATETIME NOT NULL,
    processed_at DATETIME NULL,
    processed_by BIGINT NULL,
    CONSTRAINT fk_redemption_customer FOREIGN KEY (customer_id) REFERENCES customer(id) ON DELETE CASCADE,
    CONSTRAINT fk_redemption_reward FOREIGN KEY (reward_id) REFERENCES loyalty_reward(id),
    CONSTRAINT uq_redemption_request UNIQUE (customer_id, request_token),
    CONSTRAINT ck_redemption_cost CHECK (points_cost > 0),
    CONSTRAINT ck_redemption_status CHECK (status IN ('PENDING','FULFILLED','CANCELLED')),
    INDEX idx_redemption_customer_history (customer_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Quà bếp nhỏ; giá trị chỉ dùng minh họa danh mục quà, không quy đổi thành tiền mặt.
INSERT INTO loyalty_reward (code,name,description,icon,points_cost,reference_value,stock) VALUES
('WOODEN_SPOON','Bộ thìa gỗ nhà bếp','Bộ 3 thìa gỗ dùng nấu ăn hằng ngày.','flatware',1000,25000,50),
('SILICONE_TOOLS','Bộ dụng cụ silicone','Vá và xẻng silicone cho bếp gia đình.','soup_kitchen',2500,60000,40),
('FOOD_CONTAINERS','Bộ hộp đựng thực phẩm','Bộ 3 hộp đựng thực phẩm dung tích nhỏ.','kitchen',4000,100000,30),
('SMALL_PAN','Chảo chống dính mini','Chảo 18–20 cm dành cho khẩu phần nhỏ.','skillet',6500,160000,25),
('ELECTRIC_KETTLE','Bình siêu tốc','Bình đun nước siêu tốc dung tích khoảng 1,5 lít.','kettle',10000,250000,20);
