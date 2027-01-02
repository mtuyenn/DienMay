# Cấu trúc ứng dụng

Đồ án dùng Java 21, Spring Boot MVC, Thymeleaf và MySQL trong một ứng dụng, một database. Người mua đặt hàng từ danh mục chung của cửa hàng. Các điểm nhận và kho giữ tồn riêng. Nhân viên dùng giao diện nội bộ để xử lý đơn.

| Module | Phụ trách |
|---|---|
| `auth`, `customer`, `organization`, `config` | Đăng nhập, tài khoản khách và phạm vi quyền nhân viên tại điểm bán |
| `catalog`, `marketing`, `storefront` | Sản phẩm, banner, giá ưu đãi, voucher, so sánh và giỏ phiên |
| `inventory` | Nhà cung cấp, nhập hàng, tồn theo số lượng hoặc serial |
| `orders` | Đặt đơn, giữ hàng, thanh toán VNPAY Sandbox hoặc mô phỏng, chuyển trạng thái và tổng hợp doanh thu |
| `sales` | Hóa đơn, phiếu trả và trả góp |
| `warranty` | Cấp bảo hành theo dòng bán, tra cứu và sửa chữa |
| `demo` | Chuẩn bị dữ liệu mẫu trên database demo |

Mã bắt đầu ở [com.dienmay](../src/main/java/com/dienmay). Controller nhận yêu cầu, service quyết định điều kiện nghiệp vụ, repository truy cập dữ liệu. [SecurityConfig](../src/main/java/com/dienmay/config/SecurityConfig.java) tách quyền khách và nhân viên. Ở lớp service phải kiểm tra lại chi nhánh và quyền sở hữu đơn.

**Cập nhật giao nhận:** website có vai trò `SHIPPER` và [trang giao hàng riêng](delivery.md). Admin xác nhận đơn, shipper nhận giao và xác nhận hoàn tất/thu COD; các mô tả nhân viên bàn giao bên dưới cần đọc cùng quy trình mới này. Việc hoàn tất vẫn dùng chung đường xuất hóa đơn, cập nhật kho/serial, bảo hành và điểm thưởng.

## Phân quyền

Xem [bốn vai trò và phạm vi từng nghiệp vụ](use-cases.md#bốn-vai-trò). Trang nội bộ dùng ba quyền từ bảng `role`. Khách hàng có vùng đăng nhập và giỏ hàng riêng. Giao diện chỉ hiện các mục được phép. Máy chủ kiểm tra cả quyền truy cập đường dẫn và phạm vi dữ liệu.

- [SalesAccess](../src/main/java/com/dienmay/sales/security/SalesAccess.java) kiểm tra trạng thái nhân viên, chi nhánh và quyền hiện tại. Nhân viên tra hóa đơn trong chi nhánh, kể cả hóa đơn do đồng nghiệp lập. Duyệt trả góp và hủy hóa đơn yêu cầu quản trị viên.
- [InventoryAccess](../src/main/java/com/dienmay/inventory/security/InventoryAccess.java) giới hạn dữ liệu kho theo chi nhánh. Tra cứu serial cho phép đọc một phần lịch sử phục vụ hậu mãi. Thông tin nhân viên và chứng từ được giới hạn theo quyền.
- [Schema khởi tạo V1](../src/main/resources/db/migration/V1__init_schema.sql) tạo sẵn vai trò nội bộ `ADMIN` (bảng `role`) cùng toàn bộ 43 bảng cốt lõi, thông tin vận chuyển (`shipping_carrier`, `tracking_code`, `shipped_at`), ràng buộc toàn vẹn và trigger của hệ thống. Khách hàng dùng bảng `customer` riêng.

## Quy tắc cần giữ khi sửa tiếp

1. Khi nhập, mỗi thiết bị có serial riêng nếu sản phẩm yêu cầu. Phiếu hoàn tất có chứng từ và chữ ký bên giao, bên nhận. Thay đổi nội dung sau khi ký cần ký lại.
2. Giỏ chưa trừ tồn. Đặt thành công mới giữ hàng tại điểm bán. Khách vãng lai truy cập đơn qua đúng phiên. Không dùng số điện thoại thay thông tin đăng nhập.
3. Đơn chờ thanh toán online có 15 phút. Đơn đã đặt chờ nhân viên xác nhận tối đa 24 giờ theo mặc định. Xác nhận xóa hạn giữ. [StaffOrderRules](../src/main/java/com/dienmay/orders/service/StaffOrderRules.java) kiểm soát các bước chuyển.
4. Đơn giao tận nơi đi từ `PLACED → CONFIRMED → SHIPPING → COMPLETED`. Đơn tự nhận đi qua `READY_FOR_PICKUP` thay cho `SHIPPING`. Hoàn tất xuất hóa đơn một lần. Hủy hoặc hết hạn phải giải phóng hàng đã giữ theo điều kiện.
5. [Doanh thu](../src/main/java/com/dienmay/orders/service/OnlineSalesSummary.java) bằng tổng hóa đơn của đơn online hoàn tất trừ các phiếu trả liên quan. Không cộng tiền đã nhận khi đặt đơn, thu kỳ trả góp hay hóa đơn quầy cũ lần thứ hai.
6. [Trả hàng](../src/main/java/com/dienmay/sales/service/ReturnService.java) kiểm tra ngày bán, lượng còn được trả và số tiền đã hoàn. Hủy toàn hóa đơn trong ngày khi đủ điều kiện. Trả một phần mặc định đến hết ngày bán cộng 7 ngày. Bảo hành của dòng hàng có serial đã trả bị vô hiệu.
7. Thời hạn bảo hành theo số tháng lưu khi bán. Sửa máy chuyển serial từ `SOLD` sang `IN_WARRANTY_REPAIR`. Khi trả máy hoặc hủy phiếu hợp lệ, đưa về `SOLD`.
8. [Trả góp](../src/main/java/com/dienmay/sales/service/InstallmentService.java) tính trước từ giá hiệu lực. Mỗi hồ sơ có gói, số tiền trả trước, lịch thu, người duyệt và khoản đã thu. Trang sản phẩm không tự tạo hợp đồng. Không gắn hồ sơ vào hóa đơn đã thu vượt tiền trả trước.

## Giới hạn đồ án

- Nhân viên cập nhật tình trạng giao nhận thủ công. Chưa có tài khoản shipper hoặc biên bản thu hồi sau giao thất bại.
- Có trả hàng và hoàn tiền nội bộ. Chưa hỗ trợ đổi bù chênh lệch, cách ly hàng lỗi tự động, tự tất toán hợp đồng trả góp hay chuyển tiền qua ngân hàng.
- [Quy tắc trả lượt khuyến mãi](PROMOTION-POLICY-DECISION-V11.md) đang chờ quyết định.
- Giữ các URL `/pos/invoices`, `/pos/returns` và `/pos/installments` để tránh hỏng liên kết cũ. Không có màn hình bán tại quầy. Hóa đơn quá khứ vẫn tra được theo quyền.
- Toàn bộ schema đã được gộp gọn trong [V1__init_schema.sql](../src/main/resources/db/migration/V1__init_schema.sql), chỉ chứa 43 bảng cốt lõi cho bán hàng online, kho/nhập hàng, trả hàng, trả góp, khuyến mãi và bảo hành.
- [Danh mục mẫu](../src/main/resources/demo/products.csv) dùng tên đầy đủ gồm loại thiết bị, hãng hoặc dòng máy và thông số.

## Thanh toán trong UC21

- [VnpayPaymentService](../src/main/java/com/dienmay/orders/service/VnpayPaymentService.java) tạo mã giao dịch riêng cho mỗi lần thanh toán theo tổng đơn và hạn giữ hàng. Địa chỉ cổng cố định là VNPAY Sandbox.
- Trang `/checkout/pay/vnpay/return` kiểm tra chữ ký và quyền xem đơn của khách. Nếu khách trở về trước khi có thông báo từ cổng, trang hiển thị trạng thái chờ.
- `GET /api/payments/vnpay/ipn` nhận thông báo từ cổng. Dịch vụ kiểm tra chữ ký, mã website, tham chiếu, số tiền, trạng thái và hạn giữ. Khóa đơn trước khi khóa lần thanh toán. Kết quả gửi lặp không tạo khoản thu mới. Đơn hủy hoặc hết hạn không được mở lại.
- [OrderLifecycleService](../src/main/java/com/dienmay/orders/service/OrderLifecycleService.java) ghi khoản thu, gia hạn giữ hàng và chuyển đơn sang `PLACED` trong cùng giao dịch. Khi nhận hàng, nhân viên chỉ cần xác nhận bàn giao. Hóa đơn dùng khoản thu sẵn có.
- Schema khởi tạo nằm gọn trong `V1__init_schema.sql`. Không có hàng đợi đối soát, duyệt đối soát hoặc gọi API hoàn tiền. Phiếu trả hàng sau bán chỉ ghi nhận nội bộ.
