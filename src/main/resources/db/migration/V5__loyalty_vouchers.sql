ALTER TABLE loyalty_reward
    ADD COLUMN reward_type VARCHAR(10) NOT NULL DEFAULT 'PHYSICAL',
    ADD COLUMN voucher_percent INT NULL,
    ADD COLUMN voucher_min_order DECIMAL(15,2) NULL,
    ADD COLUMN voucher_valid_days INT NULL,
    ADD CONSTRAINT ck_reward_type CHECK (reward_type IN ('PHYSICAL','VOUCHER')),
    ADD CONSTRAINT ck_reward_voucher CHECK (reward_type='PHYSICAL' OR
        (voucher_percent IS NOT NULL AND voucher_min_order IS NOT NULL AND voucher_valid_days IS NOT NULL
         AND voucher_percent IN (10,20,30) AND voucher_min_order>0 AND reference_value>0 AND reference_value<=1000000 AND voucher_valid_days BETWEEN 1 AND 365));

ALTER TABLE loyalty_redemption DROP CHECK ck_reward_delivery_method;
ALTER TABLE loyalty_redemption DROP CHECK ck_reward_delivery_contact;
ALTER TABLE loyalty_redemption
    ADD CONSTRAINT ck_reward_delivery_method CHECK (delivery_method IN ('PICKUP','DELIVERY','VOUCHER')),
    ADD CONSTRAINT ck_reward_delivery_contact CHECK (delivery_method IN ('PICKUP','VOUCHER') OR
        (receiver_name IS NOT NULL AND CHAR_LENGTH(TRIM(receiver_name))>=2 AND receiver_phone IS NOT NULL
         AND CHAR_LENGTH(receiver_phone)=10 AND delivery_address IS NOT NULL AND CHAR_LENGTH(TRIM(delivery_address))>=10));

CREATE TABLE loyalty_voucher (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    code VARCHAR(40) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    customer_id BIGINT NOT NULL,
    redemption_id BIGINT NOT NULL UNIQUE,
    discount_percent INT NOT NULL,
    min_order_amount DECIMAL(15,2) NOT NULL,
    max_discount_amount DECIMAL(15,2) NOT NULL,
    created_at DATETIME NOT NULL,
    expires_at DATETIME NOT NULL,
    used_at DATETIME NULL,
    used_order_id BIGINT NULL UNIQUE,
    CONSTRAINT fk_loyalty_voucher_customer FOREIGN KEY(customer_id) REFERENCES customer(id),
    CONSTRAINT fk_loyalty_voucher_redemption FOREIGN KEY(redemption_id) REFERENCES loyalty_redemption(id),
    CONSTRAINT fk_loyalty_voucher_order FOREIGN KEY(used_order_id) REFERENCES orders(id),
    CONSTRAINT ck_loyalty_voucher_terms CHECK (discount_percent IN (10,20,30) AND min_order_amount>0
        AND max_discount_amount>0 AND max_discount_amount<=1000000 AND expires_at>created_at),
    INDEX idx_loyalty_voucher_wallet(customer_id,expires_at,id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO loyalty_reward(code,name,description,icon,points_cost,reference_value,stock,reward_type,voucher_percent,voucher_min_order,voucher_valid_days) VALUES
('POINTS_VOUCHER_10','Voucher giảm 10%','Đơn từ 1.000.000đ, giảm tối đa 100.000đ. Dùng 1 lần trong 30 ngày, không cộng mã khác.','confirmation_number',4000,100000,1000,'VOUCHER',10,1000000,30),
('POINTS_VOUCHER_20','Voucher giảm 20%','Đơn từ 3.000.000đ, giảm tối đa 300.000đ. Dùng 1 lần trong 30 ngày, không cộng mã khác.','confirmation_number',12000,300000,1000,'VOUCHER',20,3000000,30),
('POINTS_VOUCHER_30','Voucher giảm 30%','Đơn từ 5.000.000đ, giảm tối đa 1.000.000đ. Dùng 1 lần trong 30 ngày, không cộng mã khác.','confirmation_number',40000,1000000,1000,'VOUCHER',30,5000000,30);
