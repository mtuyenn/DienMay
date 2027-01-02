# Mua ngay, tích điểm và đổi quà

## Mua ngay

Nút **Mua ngay** ở trang chi tiết mở checkout riêng cho sản phẩm, số lượng và màu đang chọn. Không thêm vào giỏ, không đưa sản phẩm đang có trong giỏ vào đơn mua ngay và không xóa giỏ sau khi đặt thành công. **Thêm vào giỏ hàng** vẫn hoạt động như trước.

Lựa chọn được giữ qua bước đăng nhập/đăng ký. Mỗi tab mua ngay có lựa chọn và token đặt hàng riêng; session giữ tối đa 10 lựa chọn gần nhất. Voucher được tính theo nội dung checkout đang mở.

## Tích điểm

- Áp dụng cho đơn mua online hoàn tất sau khi tính năng được cài đặt. Không tự cộng lại các đơn cũ.
- Mỗi **1.000đ sau giảm giá = 1 điểm**, làm tròn xuống trên tổng tiền mỗi đơn. Ví dụ: 1.499.999đ được 1.499 điểm; 10.000.000đ được 10.000 điểm.
- Đơn đang chờ, hủy hoặc hết hạn không cộng điểm. Thanh toán xong nhưng chưa hoàn tất giao nhận cũng chưa cộng.
- Chỉ cộng một lần cho một hóa đơn; cộng điểm cùng transaction hoàn tất đơn để không có điểm nếu xuất hóa đơn/lưu đơn thất bại.
- Khi trả hàng, tính lại điểm trên tổng tiền sau các lần hoàn để thu hồi đúng phần điểm tương ứng. Điểm đã dùng có thể làm số dư âm; điểm mua sau bù số thiếu trước. Khách có thể hủy quà chưa giao để hoàn lại điểm.
- Không cộng riêng từ các khoản thu kỳ trả góp. Chương trình hiện dựa trên hóa đơn của đơn online hoàn tất, tránh tính khoản thanh toán nhiều lần.

## Danh mục quà

Ngoài vật phẩm, có [voucher giảm 10%, 20%, 30% đổi bằng điểm](loyalty-vouchers.md), cấp ngay vào ví cá nhân với đơn tối thiểu, giảm tối đa và hạn dùng rõ ràng. Mỗi đơn chỉ dùng một mã chương trình hoặc một voucher cá nhân.

| Điểm | Quà | Giá trị tham khảo của quà mẫu |
|---|---|---|
| 1.000 | Bộ 3 thìa gỗ nhà bếp | 25.000đ |
| 1.500 | Dụng cụ gọt rau củ | 40.000đ |
| 1.800 | Găng tay nhấc nồi | 45.000đ |
| 2.000 | Phới đánh trứng inox | 50.000đ |
| 2.200 | Cốc sứ có quai | 55.000đ |
| 2.400 | Chổi phết silicone | 60.000đ |
| 2.500 | Bộ dụng cụ silicone | 60.000đ |
| 3.000 | Thớt nhà bếp nhỏ | 75.000đ |
| 3.500 | Kẹp gắp thực phẩm inox | 90.000đ |
| 4.000 | Bộ 3 hộp đựng thực phẩm | 100.000đ |
| 4.500 | Rây lọc inox | 110.000đ |
| 6.500 | Chảo chống dính mini | 160.000đ |
| 10.000 | Bình siêu tốc khoảng 1,5 lít | 250.000đ |

Danh mục mẫu ban đầu có 13 món, dùng [ảnh chụp sản phẩm thật lưu tại project](reward-image-sources.md). Admin có thể thêm quà và tải ảnh riêng bằng giao diện. Giá trị quà mẫu là dữ liệu minh họa của cửa hàng, không phải báo giá thị trường. Không quy đổi điểm thành tiền mặt. Tồn quà quản lý riêng với hàng bán.

## Khách sử dụng

1. Đăng nhập, mở **Tài khoản → Điểm thưởng & đổi quà** tại `/account/points`.
2. Xem điểm có thể đổi, lịch sử điểm, danh mục và số quà còn lại.
3. Chọn **Đổi quà này** khi đủ điểm và còn quà, kiểm tra điểm tại trang xác nhận.
4. Chọn **Giao tận nơi** hoặc **Nhận tại cửa hàng**. Giao tận nơi miễn phí; cần tên, số điện thoại di động Việt Nam, chọn tỉnh/thành → phường/xã rồi nhập số nhà, tên đường. Thông tin được điền sẵn từ hồ sơ và có thể chỉnh cho lượt đổi đó. Xem [hướng dẫn địa chỉ](vietnam-addresses.md).
5. Xác nhận: hệ thống trừ điểm, giữ một quà và tạo mã đổi. Địa chỉ/người nhận được lưu riêng trên lượt đổi; sửa hồ sơ sau đó không đổi địa chỉ đã đăng ký.
6. Theo dõi quà ở trạng thái **Chờ giao quà → Đang giao quà → Đã nhận quà**. Khách có thể bấm **Tôi đã nhận quà** sau khi quà được gửi. Nhận tại cửa hàng vẫn do quản trị xác nhận.
7. Có thể hủy và hoàn điểm khi chưa bàn giao quà tại cửa hàng hoặc cho vận chuyển. Quà đang giao không thể hủy bằng chức năng này.

Trang hiển thị 50 giao dịch điểm và 50 lượt đổi gần nhất. Gửi lại cùng biểu mẫu không tạo thêm lượt đổi; các yêu cầu đồng thời không được dùng trùng số dư hoặc vượt tồn quà.

## Quản trị

Đăng nhập `ADMIN`, mở **Đổi quà thành viên** tại `/admin/rewards`:

- Bấm **Thêm quà tặng** và chọn vật phẩm hoặc voucher. Vật phẩm nhập tên, mô tả, điểm đổi, giá trị tham khảo, số lượng và ảnh; dùng đồ gia dụng bếp giá trị tối đa 250.000đ. Voucher nhập thêm %/đơn tối thiểu/hạn dùng, dùng ô giá trị làm mức giảm tối đa và không bắt buộc ảnh. Xem [giới hạn voucher](loyalty-vouchers.md).
- Ảnh JPG/PNG/WEBP tối đa 2MB, kiểm tra loại và nội dung ảnh tại máy chủ. Ảnh mới lưu tại `/uploads/` trên volume Docker; không mất khi build lại ứng dụng. Nếu lưu database thất bại, ảnh vừa tải được dọn sau rollback.
- Bấm **Sửa** để đổi thông tin, điểm và ảnh. Không chọn ảnh mới thì giữ ảnh hiện có. Tồn kho không bị ghi đè từ form sửa; dùng **Bổ sung** để tăng số lượng.
- Bấm **Ẩn quà / Hiện quà** để ngừng/mở nhận lượt đổi mới. Không xóa cứng quà đã có lịch sử. Lượt đổi đã tạo vẫn giữ tên và số điểm tại lúc đổi; hủy vẫn hoàn đúng số điểm đó và được xử lý/giao như trước.
- Nếu admin đổi mức điểm khi khách đang mở trang xác nhận, yêu cầu cũ không bị trừ theo mức mới ngay: khách cần xem mức mới và xác nhận lại.
- Xem tồn quà và bổ sung số lượng.
- Xem 100 lượt đổi gần nhất.
- Với giao tận nơi: nhập **Đơn vị vận chuyển** và **Mã vận đơn**, bấm **Bàn giao vận chuyển**. Thông tin vận chuyển do quản trị nhập thủ công; chưa gọi API hãng vận chuyển.
- Bấm **Xác nhận đã giao quà** khi giao xong; quà gửi tận nơi phải qua bước vận chuyển trước. Khách cũng có thể tự xác nhận đã nhận.
- Bấm **Hủy & hoàn điểm** cho lượt còn chờ để trả điểm và tồn quà. Không gửi quà khi khách đang thiếu điểm do trả hàng. Lượt đã bàn giao vận chuyển không được hủy để lấy lại điểm.

## Cập nhật database

Flyway chạy `V2__loyalty_rewards.sql` để tạo bảng điểm/quà và `V3__reward_photos_and_delivery.sql` để bổ sung ảnh, tám món quà mới, địa chỉ giao, vận đơn và trạng thái vận chuyển. Lượt đổi cũ mặc định nhận tại cửa hàng. Giữ nguyên điểm, lượt đổi và dữ liệu hiện có.

Chức năng quản lý danh mục dùng các cột có sẵn nên không cần migration bổ sung. Mỗi yêu cầu thêm có mã riêng để chặn tạo trùng khi gửi lại; sửa/ẩn và lượt đổi đều khóa dòng quà để không làm sai tồn. Ảnh cũ sau khi thay được giữ để tránh làm hỏng liên kết đang dùng.

Khởi chạy bản cập nhật bằng:

```powershell
docker compose --env-file .env.demo up --build -d --wait --wait-timeout 600
```
