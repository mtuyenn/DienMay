# Dùng thử trên máy cá nhân

Dùng Docker Compose v2 với Docker Engine đang chạy. Cần hai cổng trống `8081` và `3307`. Nếu đã chạy bản Java và MySQL riêng trên hai cổng này, dùng luôn hai trang đăng nhập bên dưới hoặc dừng bản đó trước khi khởi động Compose.

1. Sao chép [.env.demo.example](../.env.demo.example) thành `.env.demo`. Tự đặt ba mật khẩu khác nhau cho `MYSQL_ROOT_PASSWORD`, `DB_PASSWORD` và `FLYWAY_PASSWORD`. Giữ tên database kết thúc bằng `_demo` cùng tên project riêng.
2. Chạy `bash scripts/load-demo.sh .env.demo`. Trên PowerShell có thể dùng `docker compose --env-file .env.demo up --build -d --wait --wait-timeout 600` sau khi kiểm tra `APP_PROFILE=demo` và `DEMO_SEED=true`.
3. Đợi [health](http://127.0.0.1:8081/actuator/health) báo `UP`. Mở [cửa hàng](http://127.0.0.1:8081/). Kiểm tra log bằng `docker compose --env-file .env.demo logs --tail 100 app` nếu nạp thất bại.
4. Dừng bằng `docker compose --env-file .env.demo stop`. Dữ liệu nằm trên volume của project. MySQL từ máy chủ dùng `127.0.0.1:3307`, database `dienmay_demo` và tài khoản DB trong `.env.demo`.

Mẫu demo mặc định mô phỏng thanh toán khi đặt hàng. Có thể chuyển sang [VNPAY Sandbox](#vnpay-sandbox). Không chuyển tiền thật, không dùng mật khẩu demo cho môi trường phục vụ khách. Các mật khẩu sau dành cho dữ liệu mới khởi tạo.

## Tài khoản giả lập

Nhân viên đăng nhập `/login`. Khách đăng nhập `/customer/login`.

Khách đăng nhập bình thường được đưa về trang chủ, kể cả khi giỏ đang có hàng. Nếu khách đang vào thanh toán/Mua ngay hoặc một trang tài khoản yêu cầu đăng nhập, hệ thống quay lại đúng trang đã lưu sau khi xác thực; giỏ và lựa chọn Mua ngay được giữ.

| Tài khoản | Vai trò | Mật khẩu demo |
|---|---|---|
| admin | ADMIN (quản trị toàn hệ thống: sản phẩm, kho, đơn hàng, vận chuyển, hóa đơn, trả hàng, bảo hành, trả góp, khuyến mãi, doanh thu) | Admin@123 |
| giaohang | SHIPPER (nhận đơn đã xác nhận, giao hàng và xác nhận thu COD/hoàn tất) | GiaoHang@123 |
| khach1@dienmay.example.test đến khach5@dienmay.example.test | CUSTOMER (khách mua hàng trực tuyến) | Customer@123 |


Mở [đăng nhập nhân viên](http://127.0.0.1:8081/login) hoặc [đăng nhập khách](http://127.0.0.1:8081/customer/login). Admin xác nhận đơn; tài khoản `giaohang` được chuyển đến [trang giao hàng](http://127.0.0.1:8081/delivery) để nhận và hoàn tất đơn giao tận nơi. Xem [quy trình giao hàng](delivery.md).

Để trình diễn trả góp, đăng nhập `admin` lập hồ sơ trả góp tại `/pos/installments`, duyệt và ghi nhận thu từng kỳ. Dùng thông tin khách giả. Lịch thu và đơn mua trả thẳng là hai hồ sơ độc lập.

Bản nâng cấp giữ tên đăng nhập và mật khẩu đã có. Tài khoản quản lý cũ chuyển sang phạm vi nhân viên tại chi nhánh. Tài khoản tạo theo mẫu mới chỉ được thêm một lần trên profile demo có bật nạp dữ liệu.

## Dữ liệu mẫu

Lần đầu nạp, [DemoDataLoader](../src/main/java/com/dienmay/demo/DemoDataLoader.java) tạo tài khoản, điểm nhận, nhà cung cấp, danh mục, sản phẩm và tồn đầu kỳ. Tài khoản admin có thể trình diễn toàn bộ các bước nội bộ. Đơn hàng, hợp đồng và bảo hành xuất hiện khi thực hiện nghiệp vụ tương ứng. Dữ liệu nạp trước đó được giữ nguyên khi nhật ký báo đã hoàn tất.

Ảnh minh họa và ghi chú nguồn ở [thư mục demo](../src/main/resources/demo/ASSET-SOURCES.md). Chỉ dùng số điện thoại, email và thông tin định danh giả. Dùng tài khoản admin khi cần duyệt voucher hoặc hợp đồng trả góp.

## VNPAY Sandbox

UC21 dùng cổng thử nghiệm của VNPAY. Cần `vnp_TmnCode` và `vnp_HashSecret` của website thử nghiệm. Chỉ điền chúng trong tệp cấu hình riêng trên máy. Không đưa khóa vào mã nguồn, tệp mẫu hoặc biểu mẫu mua hàng.

### Chạy JAR với profile demo

1. Làm việc ở thư mục gốc dự án. Nếu chưa có `.env.vnpay`, sao chép [.env.vnpay.example](../.env.vnpay.example) thành `.env.vnpay`. Tệp riêng này đã được Git bỏ qua.
2. Đặt `app.order.online-payment-mode=VNPAY_SANDBOX`. Điền mã website vào `app.order.vnpay.tmn-code` và khóa vào `app.order.vnpay.hash-secret`. Không đặt dấu nháy quanh giá trị.
3. Khởi động lại ứng dụng. Nếu dùng trình chạy riêng `.env.local-demo/demo.py` trên máy đã cài sẵn, chạy hai lệnh sau từ thư mục dự án.

```powershell
python .env.local-demo/demo.py stop
python .env.local-demo/demo.py start
```

Để trở về chế độ mô phỏng, đặt `app.order.online-payment-mode=SIMULATED` rồi khởi động lại bản demo có bật cờ mô phỏng.

### Chạy Docker Compose

Trong `.env.demo`, đặt `ONLINE_PAYMENT_MODE=VNPAY_SANDBOX`, `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET` và `VNPAY_RETURN_URL` theo [.env.demo.example](../.env.demo.example). Chạy `docker compose --env-file .env.demo up -d --build app`. Compose dùng bộ biến này thay cho tệp của bản JAR.

### Diễn tập một đơn

1. Mở [cửa hàng](http://127.0.0.1:8081/), thêm sản phẩm vào giỏ, nhập thông tin nhận, chọn **VNPAY Sandbox**, đặt hàng và bấm **Thanh toán qua VNPAY** trong chi tiết đơn.
2. Kiểm tra mã đơn và tổng tiền, bấm **Thanh toán qua VNPAY Sandbox**. Chỉ sử dụng thông tin thử nghiệm do VNPAY cung cấp ở trang Sandbox.
3. VNPAY đưa trình duyệt về `http://127.0.0.1:8081/checkout/pay/vnpay/return`. Giữ nguyên trình duyệt và tên máy đã dùng để mua hàng. Nếu truy cập web qua địa chỉ khác, đổi phần đầu URL trả về cho khớp.
4. Để đơn tự chuyển sang đã thanh toán, cấu hình với VNPAY địa chỉ IPN dạng `https://<ten-mien-demo>/api/payments/vnpay/ipn` trỏ tới ứng dụng. Máy chủ VNPAY không truy cập được `127.0.0.1` trên máy cá nhân. Nếu chưa có IPN, trang kết quả sẽ chờ xác nhận. Có thể dùng mô phỏng để trình diễn trọn quy trình khi máy chỉ chạy cục bộ.
5. Sau khi có IPN hợp lệ, tải lại trang, mở [đơn nhân viên](http://127.0.0.1:8081/staff/orders), xác nhận, chuẩn bị hàng rồi hoàn tất. Không thu thêm tiền cho đơn online đã thanh toán.

Không có quy trình đối soát. Hủy đơn đã thanh toán qua Sandbox chỉ nhả hàng và giữ thông tin khoản thu. Bản demo không gọi API hoàn tiền của VNPAY.

## Xem dữ liệu trong MySQL Workbench

Khi web chạy ở cổng 8081, MySQL của bản demo lắng nghe ở `127.0.0.1:3307`. Trong MySQL Workbench, tạo kết nối bằng dấu **+** cạnh **MySQL Connections**, chọn **Standard (TCP/IP)**, đặt tên kết nối `Nhật Nam Demo`. Dùng tên database `dienmay_demo` với cấu hình mặc định.

- Bản chạy trực tiếp trên máy Windows có thư mục `.env.local-demo` dùng chung tài khoản `root` cho Spring Boot, Flyway và Workbench. Mật khẩu database là giá trị của khóa `root` trong `.env.local-demo/db-local.json` trên máy đó. Không chia sẻ hoặc đưa tệp này lên Git.
- Có thể mở trực tiếp `C:\nhat-nam\.env.local-demo\tables.cmd` để xem danh sách bảng và sản phẩm mẫu. Công cụ đọc mật khẩu tại máy. Tài khoản root chỉ dành cho bản demo cục bộ này.
- Với Docker Compose, dùng `DB_USER` và `DB_PASSWORD` trong `.env.demo`.

Chọn **Test Connection**, lưu và mở kết nối. Trong **Schemas**, nhấn làm mới rồi mở **dienmay_demo → Tables**. Nhấp phải một bảng và chọn **Select Rows - Limit 1000**. Có thể mở [tập lệnh chỉ đọc](xem-du-lieu.sql) trong Workbench và nhấn **Ctrl+Enter** để chạy câu lệnh tại vị trí con trỏ.

| Chức năng | Bảng nên xem trước |
|---|---|
| Sản phẩm và ảnh | `product`, `category`, `brand`, `product_image`. Ảnh chính nằm ở `product.image_url` |
| Tài khoản | `customer`, `employee`, `role` |
| Nhập hàng, tồn kho | `goods_receipt`, `goods_receipt_item`, `serial_item`, `stock_quantity` |
| Đặt hàng, giao nhận | `orders`, `order_item`, `order_status_history` |
| Thanh toán, VNPay | `order_payment`, `payment_attempt` |
| Hóa đơn và trả hàng | `invoice`, `invoice_item`, `sales_return`, `sales_return_item` |
| Trả góp | `installment_plan`, `installment_contract`, `installment_schedule` |
| Bảo hành | `warranty`, `warranty_ticket`, `warranty_ticket_history` |
