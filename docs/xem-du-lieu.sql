-- MySQL Workbench, kết nối 127.0.0.1 cổng 3307 bằng tài khoản root của bản demo cục bộ.
-- Chọn schema dienmay_demo rồi đặt con trỏ trong câu cần xem và nhấn Ctrl+Enter.
-- Các câu lệnh dưới đây chỉ đọc dữ liệu.
USE dienmay_demo;
SELECT DATABASE() AS ten_database, @@port AS cong_mysql, CURRENT_USER() AS tai_khoan;
SHOW TABLES;

-- Danh mục, hãng và sản phẩm
SELECT p.id, p.sku, p.name AS san_pham, c.name AS danh_muc, b.name AS hang,
       p.price AS gia_ban, p.status AS trang_thai
FROM product p
JOIN category c ON c.id = p.category_id
JOIN brand b ON b.id = p.brand_id
ORDER BY p.id;

-- Vai trò của nhân viên. Khách hàng có bảng customer riêng.
SELECT id, code, name FROM role ORDER BY id;

-- Nhập hàng và tồn kho. Hàng theo số serial lưu từng thiết bị trong serial_item.
SELECT id, code, supplier_id, branch_id, status, created_at
FROM goods_receipt ORDER BY id DESC LIMIT 30;

SELECT s.branch_id, p.sku, p.name, s.status, COUNT(*) AS so_thiet_bi
FROM serial_item s JOIN product p ON p.id = s.product_id
GROUP BY s.branch_id, p.id, p.sku, p.name, s.status
ORDER BY s.branch_id, p.id, s.status;

SELECT s.branch_id, p.sku, p.name, s.quantity, s.reserved_qty
FROM stock_quantity s JOIN product p ON p.id = s.product_id
ORDER BY s.branch_id, p.id;

-- Đơn hàng, chi tiết và trạng thái thanh toán
SELECT id, code, created_at, status, payment_method, delivery_type, total_amount
FROM orders ORDER BY id DESC LIMIT 30;

SELECT o.code, p.sku, p.name, i.quantity, i.unit_price, i.line_total
FROM order_item i
JOIN orders o ON o.id = i.order_id
JOIN product p ON p.id = i.product_id
ORDER BY o.id DESC, p.id LIMIT 50;

SELECT id, order_id, status FROM order_payment ORDER BY id DESC LIMIT 30;

-- Trả góp, đổi trả và bảo hành
SELECT contract_code, order_id, term_months, monthly_amount, status
FROM installment_contract ORDER BY id DESC LIMIT 30;

SELECT code, invoice_id, type, refund_total, created_at
FROM sales_return ORDER BY id DESC LIMIT 30;

SELECT code, warranty_id, status, received_at, completed_at
FROM warranty_ticket ORDER BY id DESC LIMIT 30;
