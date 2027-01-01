# Kiểm tra trước khi trình diễn

Dùng tài khoản và database [demo](demo.md). Các thao tác tạo đơn và phiếu chỉ dành cho môi trường thử. Xem [danh mục nghiệp vụ](use-cases.md).

| Tình huống | Kết quả cần thấy |
|---|---|
| Đăng nhập thủ kho | Truy cập phiếu nhập và tồn kho. Không mở được đơn hàng hoặc trả góp |
| Mở đơn bằng nhân viên ở chi nhánh khác | Không thấy đơn trong danh sách. Không mở được đơn, hóa đơn và màn hình trả hàng bằng đường dẫn trực tiếp |
| Nhân viên lập hồ sơ trả góp ở CN2, quản trị viên duyệt từ HQ | Chỉ quản trị viên có nút duyệt. Nhân viên CN2 có thể thu từng kỳ sau duyệt |
| Nhập một sản phẩm có serial và chứng từ | Chỉ tăng tồn khi hoàn tất. Serial trùng bị từ chối |
| Lọc theo hãng, so sánh hai máy, thêm giỏ | Đúng giá, đúng sản phẩm và số lượng |
| Đặt giao COD rồi hủy trước xác nhận | Đơn có mã, lượng giữ được nhả sau hủy |
| Chọn Sandbox, đặt hàng và mở trang thanh toán | Hiện nút VNPAY và đúng tổng tiền, không có nút tự xác nhận thành công |
| Quay về trước khi có IPN, sau đó nhận IPN hợp lệ | Ban đầu chờ xác nhận. Sau khi tải lại, đơn đã thanh toán. Gửi lặp không tạo khoản thu khác |
| Chọn online và mô phỏng thành công | Đơn chuyển từ chờ thanh toán sang đã đặt, không thu lại khi giao |
| Xác nhận, giao, hoàn tất và tra hóa đơn | Một đơn có một hóa đơn. Doanh thu chỉ tính đơn đã hoàn tất |
| Thử trả hàng trong hạn | Có phiếu trả, số tiền hoàn giảm doanh thu và cập nhật tồn |
| Tra serial đã bán rồi mở phiếu sửa | Theo dõi được trạng thái sửa và trả máy |
| Chọn gói trả góp, tạo hồ sơ riêng, duyệt và thu kỳ đầu | Dư nợ giảm đúng kỳ. Không ghi thu kỳ đó hai lần |

Kiểm tra nhanh bằng `mvn "-Dtest=VnpayCryptoTest,VnpayWebSecurityTest,InstallmentCalculatorTest,InstallmentWebTest,SecurityRulesTest,DemoCatalogTest,OrderWebTest,StorefrontWebTest" test`. Các bài tích hợp `*IT` cần Docker. Dữ liệu bán tại quầy phục vụ việc dựng hóa đơn trong kiểm thử cũ nằm ở `src/test` và không đóng gói vào ứng dụng.
