-- Giữ nguyên điểm/lượt đổi đã có; bổ sung ảnh quà và giao tận nơi.
ALTER TABLE loyalty_reward ADD COLUMN image_url VARCHAR(255) NULL;
ALTER TABLE loyalty_redemption
    ADD COLUMN delivery_method VARCHAR(10) NOT NULL DEFAULT 'PICKUP',
    ADD COLUMN receiver_name VARCHAR(100) NULL,
    ADD COLUMN receiver_phone VARCHAR(10) NULL,
    ADD COLUMN delivery_address VARCHAR(255) NULL,
    ADD COLUMN shipping_carrier VARCHAR(60) NULL,
    ADD COLUMN tracking_code VARCHAR(60) NULL,
    ADD COLUMN shipped_at DATETIME NULL,
    ADD COLUMN delivered_at DATETIME NULL,
    ADD COLUMN shipping_fee DECIMAL(15,2) NOT NULL DEFAULT 0;
ALTER TABLE loyalty_redemption DROP CHECK ck_redemption_status;
ALTER TABLE loyalty_redemption
    ADD CONSTRAINT ck_redemption_status CHECK (status IN ('PENDING','SHIPPING','FULFILLED','CANCELLED')),
    ADD CONSTRAINT ck_reward_delivery_method CHECK (delivery_method IN ('PICKUP','DELIVERY')),
    ADD CONSTRAINT ck_reward_shipping_fee CHECK (shipping_fee >= 0),
    ADD CONSTRAINT ck_reward_delivery_contact CHECK (
        delivery_method='PICKUP' OR
        (receiver_name IS NOT NULL AND CHAR_LENGTH(TRIM(receiver_name))>=2
         AND receiver_phone IS NOT NULL AND CHAR_LENGTH(receiver_phone)=10
         AND delivery_address IS NOT NULL AND CHAR_LENGTH(TRIM(delivery_address))>=10)
    );

UPDATE loyalty_reward SET image_url='/images/rewards/wooden-spoons.jpg',description='Bộ 3 dụng cụ gỗ gồm thìa và xẻng dùng nấu ăn hằng ngày.' WHERE code='WOODEN_SPOON';
UPDATE loyalty_reward SET image_url='/images/rewards/silicone-tools.jpg',description='Bộ 2 phới silicone cán tre dùng trộn và vét bột.' WHERE code='SILICONE_TOOLS';
UPDATE loyalty_reward SET image_url='/images/rewards/food-containers.jpg' WHERE code='FOOD_CONTAINERS';
UPDATE loyalty_reward SET image_url='/images/rewards/small-pan.jpg',description='Chảo chống dính cỡ nhỏ, đường kính khoảng 23 cm.' WHERE code='SMALL_PAN';
UPDATE loyalty_reward SET image_url='/images/rewards/electric-kettle.jpg' WHERE code='ELECTRIC_KETTLE';

INSERT INTO loyalty_reward(code,name,description,icon,points_cost,reference_value,stock,image_url) VALUES
('VEGETABLE_PEELER','Dụng cụ gọt rau củ','Dao bào rau củ nhỏ gọn, có lỗ treo tiện cất giữ.','eco',1500,40000,50,'/images/rewards/vegetable-peeler.jpg'),
('OVEN_MITT','Găng tay nhấc nồi','Găng vải liền đôi dùng nhấc khay và dụng cụ bếp nóng.','oven',1800,45000,40,'/images/rewards/oven-mitt.jpg'),
('KITCHEN_WHISK','Phới đánh trứng inox','Phới lồng inox dùng đánh trứng và trộn nguyên liệu.','blender',2000,50000,50,'/images/rewards/whisk.jpg'),
('CERAMIC_MUG','Cốc sứ có quai','Cốc sứ màu xanh nhạt, dung tích khoảng 400 ml.','coffee',2200,55000,40,'/images/rewards/ceramic-mug.jpg'),
('SILICONE_BRUSH','Chổi phết silicone','Chổi phết sốt và dầu dùng khi nướng, dễ vệ sinh.','brush',2400,60000,40,'/images/rewards/silicone-brush.jpg'),
('CUTTING_BOARD','Thớt nhà bếp nhỏ','Thớt nhựa màu trắng có lỗ treo, dùng sơ chế rau củ.','countertops',3000,75000,35,'/images/rewards/cutting-board.jpg'),
('FOOD_TONGS','Kẹp gắp thực phẩm inox','Kẹp gắp dài dùng khi nấu ăn và bày món.','flatware',3500,90000,30,'/images/rewards/food-tongs.jpg'),
('KITCHEN_STRAINER','Rây lọc inox','Rây có tay cầm dùng lọc nước và sơ chế thực phẩm.','filter_alt',4500,110000,30,'/images/rewards/strainer.jpg');
