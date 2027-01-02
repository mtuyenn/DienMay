INSERT INTO role(code,name) VALUES ('SHIPPER','Nhân viên giao hàng');

ALTER TABLE orders
    ADD COLUMN delivery_employee_id BIGINT NULL,
    ADD CONSTRAINT fk_order_delivery_employee FOREIGN KEY (delivery_employee_id) REFERENCES employee(id),
    ADD INDEX idx_order_delivery_queue (delivery_type,status,delivery_employee_id,created_at);
