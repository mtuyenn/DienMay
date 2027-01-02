# Đổi điểm lấy voucher và dùng một mã mỗi đơn

## Ba voucher mẫu

| Voucher | Điểm đổi | Đơn từ | Giảm tối đa | Hạn dùng |
|---|---:|---:|---:|---|
| 10% | 4.000 | 1.000.000đ | 100.000đ | 30 ngày từ lúc đổi |
| 20% | 12.000 | 3.000.000đ | 300.000đ | 30 ngày từ lúc đổi |
| 30% | 40.000 | 5.000.000đ | 1.000.000đ | 30 ngày từ lúc đổi |

“Đơn từ” bao gồm đúng mức tối thiểu. Ví dụ voucher 30% với đơn 5.000.000đ giảm 1.000.000đ do giới hạn tối đa, còn trả 4.000.000đ. Điều kiện tính trên tổng giá hàng **sau ưu đãi sản phẩm, trước giảm bằng mã**, không tính trên giá niêm yết ban đầu.

Điểm đổi theo mức tham khảo tối thiểu 1 điểm cho mỗi 25đ giảm tối đa, tương ứng tỷ lệ giá trị quà nhỏ hiện có. Đây là giới hạn chương trình; không thay cho việc tính biên lợi nhuận thực tế của từng sản phẩm.

## Khách sử dụng

1. Mở **Tài khoản → Điểm thưởng & đổi quà**, chọn voucher và xem đầy đủ điều kiện trước khi xác nhận.
2. Hệ thống trừ điểm, giảm một suất và cấp ngay mã riêng vào **Ví voucher của tôi**. Không nhập địa chỉ hoặc chờ giao. Mỗi mã dùng một lần, chỉ tài khoản đã đổi sử dụng được.
3. Thêm hàng vào giỏ hoặc chọn Mua ngay. Ở thanh toán, mở **Voucher trong tài khoản của tôi** để xem các mã, điều kiện và hạn dùng; chọn **Dùng mã này**. Mã chương trình vẫn có thể nhập thủ công.
4. Chỉ có **một ô mã và một khoản giảm bằng mã** cho mỗi đơn. Mã mới thay mã cũ; bấm **Bỏ mã** để quay về tổng tiền trước mã. Không ghép mã bằng dấu phẩy, khoảng trắng hoặc ký tự khác.
5. Mã thiếu điều kiện, đã dùng, hết hạn hoặc thuộc người khác bị từ chối ở máy chủ. Gửi hai đơn đồng thời cũng chỉ một đơn dùng được cùng một mã.

Ví hiển thị tối đa 100 mã gần nhất, gồm còn hiệu lực, đã dùng và hết hạn. Chưa đủ đơn tối thiểu thì nút dùng mã bị khóa kèm điều kiện; nhập thủ công vẫn được máy chủ kiểm tra lại.

## Vòng đời và hoàn mã

- Mã được giữ/dùng khi đặt đơn thành công, cùng giao dịch lưu đơn và giữ hàng. Đặt thất bại thì mã không mất. Gửi lại cùng token đặt đơn không dùng mã lần hai.
- Hủy hoặc hết hạn đơn trước hoàn tất sẽ nhả voucher cá nhân để dùng lại nếu vẫn còn hạn. **Không gia hạn lại 30 ngày** khi nhả mã.
- Trả hàng sau hoàn tất không cấp lại mã. Điểm mua hàng tính trên tiền sau giảm; khi trả hàng vẫn thu hồi điểm theo quy trình hiện có.
- Voucher đã cấp không hủy lượt đổi để hoàn điểm, không chuyển tài khoản, không đổi tiền mặt. Điều kiện in trên mã là bản chụp lúc đổi; admin sửa chương trình sau đó không thay đổi mã đã cấp.
- Quy tắc hoàn mã này áp dụng cho mã đổi điểm cá nhân; lượt dùng mã chương trình chung vẫn theo chính sách cũ của module marketing.

## Admin

Tại **Đổi quà thành viên → Thêm quà tặng**, chọn loại **Voucher giảm giá**. Nhập điểm, % (10/20/30), đơn tối thiểu, mức giảm tối đa, hạn dùng và số suất. Voucher không bắt buộc ảnh. Vật phẩm vẫn cần ảnh và có giá trị tối đa 250.000đ.

Voucher giảm tối đa 1.000.000đ; điểm đổi không thấp hơn `ceil(giảm tối đa / 25)`, đơn tối thiểu từ 100.000đ, hạn 1–365 ngày. Mức giảm tối đa không được lớn hơn phần trăm giảm của đơn tối thiểu. Sửa/ẩn chỉ tác động lượt đổi mới; không chuyển loại của quà đã tạo.

Migration `V5__loyalty_vouchers.sql` thêm loại quà, bảng mã cá nhân và ba lựa chọn mẫu. Không cấp voucher hay trừ điểm tự động cho tài khoản cũ. Mã cá nhân dùng tiền tố `LP-`; module mã chương trình không được tạo mã trùng tiền tố này.

Các kiểm thử bao gồm quyền sở hữu, mức tối thiểu, trần giảm, hạn dùng, một mã mỗi đơn, chống dùng đồng thời, rollback, hủy trả mã, ví và luồng Mua ngay.
