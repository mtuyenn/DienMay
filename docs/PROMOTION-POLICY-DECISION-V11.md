# Chính Sách Hoàn Lượt Voucher & Suất Flash Sale (Chờ Phê Duyệt)

Đề xuất đang chờ duyệt. Hiện hệ thống chưa tự trả lượt đã dùng khi đơn bị hủy hoặc hết hạn.

## Bảng quyết định đề xuất theo từng kịch bản

| Kịch bản | Trạng thái đơn | Đề xuất hoàn lượt Voucher (`used_count`) | Đề xuất hoàn suất Flash Sale (`used_count`) | Lý do nghiệp vụ |
|---|---|---|---|---|
| **1. Đơn ONLINE chưa thu hết hạn / khách hủy** | `PENDING_PAYMENT` → `EXPIRED` / `CANCELLED` | **Hoàn lại đúng 1 lượt** | **Hoàn lại đúng số suất đã giữ** | Chưa phát sinh thanh toán; tránh kẻ xấu tạo đơn giả rồi bỏ để khóa sạch mã giảm giá & suất Flash Sale. |
| **2. Đơn ONLINE đã thu hủy trước khi xuất HĐ** | `PLACED` / `CONFIRMED` / `SHIPPING` / `READY_FOR_PICKUP` → `CANCELLED` | **Cần chốt** (khuyến nghị: hoàn nếu cửa hàng hủy / không hoàn nếu khách lạm dụng) | **Cần chốt** (khuyến nghị: hoàn suất nếu chiến dịch vẫn đang chạy) | Tránh thất thoát ngân sách khuyến mãi hoặc khách hủy đặt lại liên tục. |
| **3. Đơn COD / PAY_AT_STORE hủy trước hoàn tất** | `PLACED` / `CONFIRMED` / `SHIPPING` / `READY_FOR_PICKUP` → `CANCELLED` | **Hoàn lại 1 lượt** (nếu chiến dịch chưa kết thúc) | **Hoàn lại số suất** (nếu chiến dịch chưa kết thúc) | Khách chưa nhận hàng, chưa phát sinh doanh thu. |
| **4. Hủy hóa đơn (`FULL_CANCEL`) hoặc Trả hàng (`PARTIAL_RETURN`)** | `invoice` đã xuất | **KHÔNG tự động hoàn** (hoặc cần ADMIN cấp lại) | **KHÔNG tự động hoàn** | Giao dịch bán đã hoàn tất; hoàn tự động dễ tạo vòng lặp trục lợi khuyến mãi. |

## Thiết kế kỹ thuật khi được phê duyệt (không suy ngược theo giá)
- Thêm cột `voucher_id BIGINT NULL`, `promotion_released_at DATETIME(6) NULL` trên `orders`, và `campaign_id BIGINT NULL`, `campaign_qty INT NOT NULL DEFAULT 0` trên `order_item`.
- Giải phóng tối đa **1 lần** trong cùng giao dịch `OrderLifecycleService.releaseReservation()` (kiểm tra `promotion_released_at IS NULL`), bỏ qua an toàn với dữ liệu lịch sử không có `voucher_id`/`campaign_id`.
