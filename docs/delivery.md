# Trang nhân viên giao hàng

## Dùng thử

- Đăng nhập tại `/login` bằng **giaohang / GiaoHang@123** trên bản demo có `DEMO_SEED=true`. Sau đăng nhập tự mở `/delivery`.
- Tài khoản có vai trò `SHIPPER`, tách quyền khỏi `ADMIN`. Không được vào kho, doanh thu, quản trị sản phẩm, hóa đơn hoặc trang xử lý đơn của admin.
- Admin tiếp tục đăng nhập bằng tài khoản hiện có. Không đặt lại mật khẩu hay điểm khách khi nâng cấp.

## Quy trình đơn mua hàng

1. Khách đặt đơn và thanh toán online hoặc chọn COD.
2. Admin mở `/staff/orders`, bấm **Xác nhận đơn hàng**. Đơn `CONFIRMED` tự xuất hiện ở **Chờ nhận giao** tại `/delivery`.
3. Nhân viên giao hàng mở chi tiết, kiểm tra kho lấy hàng, người nhận, điện thoại, địa chỉ và danh sách sản phẩm; bấm **Nhận giao đơn này** sau khi lấy hàng.
4. Hệ thống gắn người giao, chuyển đơn sang `SHIPPING`, tạo mã `GH-<mã đơn>` nếu chưa có và ghi lịch sử. Đơn chuyển vào **Đang giao của tôi**. Hai người bấm cùng lúc chỉ một người nhận được.
5. Sau khi bàn giao đủ hàng, nhân viên đánh dấu xác nhận và bấm **Hoàn thành giao hàng**. Với COD, nhập tiền mặt thực nhận từ khách, tối thiểu bằng tổng thanh toán; phần chênh lệch được ghi là tiền thối. Đơn online không nhận thêm tiền.
6. Hệ thống hoàn tất đơn, ghi khoản thu COD hoặc dùng khoản thu online đã có, xuất một hóa đơn, cập nhật kho/serial, cấp bảo hành theo hàng bán và cộng điểm. Các bước trong cùng giao dịch; lỗi thì không hoàn tất dở dang. Đơn xuất hiện ở **Lịch sử giao**.

Admin theo dõi trạng thái, mã vận đơn và lịch sử; không còn nút nhận giao hoặc hoàn tất đơn giao tận nơi. Máy chủ cũng chặn yêu cầu cũ gửi trực tiếp lên đường dẫn chuyển trạng thái của admin. Đơn tự nhận tại cửa hàng cũ vẫn giữ nhánh bàn giao riêng.

## Quyền và tình huống đặc biệt

- Hàng đợi giao nội bộ dùng chung các kho: shipper thấy đơn đã xác nhận chưa có người nhận, kèm kho lấy hàng. Đơn đang giao/lịch sử chỉ hiển thị cho người đã nhận đơn đó. Không lọc hàng đợi theo chi nhánh tài khoản HQ.
- Chỉ người đã nhận đơn mới được hoàn tất. Tài khoản ngừng hoạt động, đổi vai trò hoặc ngừng chi nhánh bị chặn ở cả request và service.
- Đơn chưa được xác nhận, đã hủy hoặc hết hạn không nhận giao được. Đơn bị admin hủy trong lúc giao không thể tiếp tục hoàn tất; nhân viên cần tải lại trang.
- Gửi lại cùng thao tác nhận giao/hoàn tất sau khi thành công không tạo thêm người giao, hóa đơn, khoản thu hay điểm.
- Đơn `SHIPPING` từ phiên bản trước chưa có người giao vẫn xuất hiện ở Chờ nhận giao để tiếp tục xử lý; giữ mã vận đơn/đơn vị vận chuyển cũ nếu đã có.
- Chức năng khách xác nhận đã nhận của đơn online vẫn được giữ. Nếu khách xác nhận trước thì đơn đã hoàn tất được phản ánh ở lịch sử giao, không xuất hóa đơn lần hai.
- Trang giao hàng hiện xử lý **đơn mua hàng**. Quy trình đổi quà vẫn theo [chức năng đổi quà](loyalty.md).
- Đây là giao hàng nội bộ, chưa có API hãng vận chuyển, định vị GPS, phân tuyến tự động, trạng thái giao thất bại, đối soát hoặc bàn giao tiền COD về quỹ. Không mô tả việc ghi nhận COD là đã đối soát tiền.

## Cài đặt và kiểm tra

Migration `V4__delivery_staff.sql` thêm vai trò SHIPPER và người giao trên đơn. Tài khoản mẫu được bổ sung khi khởi động profile demo đã bật nạp dữ liệu, kể cả database đã nạp trước đó; không xóa dữ liệu cũ. Môi trường ngoài demo cần cấp tài khoản nhân viên với vai trò SHIPPER, không tự tạo mật khẩu demo.

```powershell
docker compose --env-file .env.demo up --build -d --wait --wait-timeout 600
```

Kiểm thử chính: `DeliveryWorkflowIT` kiểm tra luồng COD/online, phân quyền hai chiều, CSRF, thu hồi phiên, nhận đơn đồng thời, số tiền thiếu, thao tác lặp và trang giao hàng. `LoyaltyWorkflowIT` kiểm tra tích điểm/hoàn điểm sau luồng giao mới. Các IT dùng MySQL Testcontainers độc lập với database demo.
