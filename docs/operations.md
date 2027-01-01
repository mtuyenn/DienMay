# Cấu hình chạy đồ án

Dùng [hướng dẫn demo](demo.md) và [.env.demo.example](../.env.demo.example). [Docker Compose](../docker-compose.yml) mở website trên cổng 8081, MySQL trên 3307 ở máy cá nhân. Bên trong Compose, địa chỉ MySQL là `mysql:3306`. Tránh chạy hai bản cùng cổng.

- `APP_PROFILE=demo`, `DB_NAME=dienmay_demo` và `DEMO_SEED=true` dùng để khởi tạo dữ liệu mẫu. Tách mật khẩu MySQL khỏi tài khoản website.
- Dùng `ONLINE_PAYMENT_MODE=SIMULATED` với cờ mô phỏng trong mẫu demo. `DISABLED` để tắt. Để thử qua cổng, chọn `VNPAY_SANDBOX` và cấu hình theo [hướng dẫn](demo.md#vnpay-sandbox). Khi đã chọn Sandbox mà thiếu khóa, lựa chọn online sẽ ẩn. Không tự chuyển sang mô phỏng.
- Quên mật khẩu cần hộp thư thử nghiệm và cấu hình SMTP. Chưa có SMTP thì dùng tài khoản mẫu để thuyết trình.
- Volume ảnh sản phẩm và kho tệp riêng cho chứng từ phải tách biệt. Dùng `docker compose --env-file .env.demo stop` để dừng mà giữ dữ liệu.
- Khi sửa schema, thêm migration mới. Không sửa migration đã chạy hoặc dùng dữ liệu thật cho bài demo.

Đóng gói bằng `mvn -DskipTests package`. Nếu đã chạy một bản trước đó bằng JAR, dừng ứng dụng trước khi dùng `mvn clean package` để tránh giữ lớp cũ. JDK 21 là phiên bản đích của dự án.
