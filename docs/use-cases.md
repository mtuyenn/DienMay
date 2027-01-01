# Điện máy Nhật Nam · Phạm vi đồ án thương mại điện tử

**34 use case · 6 luồng chính · 2 vai trò · 2 nhóm hỗ trợ.** Cửa hàng B2C bán thiết bị điện tử, điện máy và gia dụng trực tuyến. Mục tiêu trình diễn là đi được từ sản phẩm có tồn đến đơn đã giao có mã vận đơn, khách xác nhận nhận hàng (hoặc thu COD), có hóa đơn và tra được bảo hành.

## Cách đọc

- **28 use case** phục vụ 6 luồng. **6 use case hỗ trợ** gồm 5 mục tài khoản và 1 mục doanh thu. Các bước kỹ thuật như khóa tồn, gửi lại biểu mẫu, ghi lịch sử và hết hạn giữ hàng là điều kiện của nghiệp vụ liên quan.
- **Người mua** duyệt sản phẩm và giỏ hàng công khai; **bắt buộc đăng nhập tài khoản khách** (`/customer/login`) để vào trang đặt hàng (`/checkout`). Nhân viên và thủ kho thao tác trong chi nhánh của mình. Quản trị viên được thao tác trên toàn hệ thống. Hệ thống xử lý tự động theo trạng thái.
- Đếm theo kết quả người dùng muốn đạt. Nhiều thao tác trên cùng hồ sơ được gộp. Ví dụ, tạo, duyệt, khóa một voucher là một mục quản lý voucher. Hợp đồng trả góp có bước duyệt và thu tiền riêng vì mỗi bước có người chịu trách nhiệm, thời điểm và kết quả độc lập.

### Hai vai trò

| Vai trò | Phạm vi |
|---|---|
| `ADMIN` | Quản trị toàn bộ hệ thống: sản phẩm, danh mục, thương hiệu, nhà cung cấp, nhập kho/tồn kho, khuyến mãi, banner, xử lý đơn hàng & bàn giao vận chuyển (đơn vị vận chuyển + mã vận đơn), hóa đơn, trả hàng, bảo hành, trả góp và doanh thu online |
| `CUSTOMER` | Đăng nhập mua hàng trực tuyến (giao tận nơi), thanh toán COD/VNPAY Sandbox/mô phỏng, theo dõi mã vận đơn, tự xác nhận đã nhận hàng (đơn online), theo dõi đơn và bảo hành điện tử của mình |

Quyền `ADMIN` nằm trong bảng `role`, quyền `CUSTOMER` thuộc tài khoản ở bảng `customer`. VNPAY Sandbox là hệ thống ngoài.

## Sáu luồng trình diễn

| Luồng | Use case | Đường đi và kết quả |
|---|---|---|
| 1. Chuẩn bị hàng | 06–14 · 9 | Danh mục và hãng → sản phẩm → nhập hàng → kiểm tra tồn → bật ưu đãi nếu có |
| 2. Mua sắm | 15–19 · 5 | Trang chủ → lọc tivi → xem chi tiết → so sánh → giỏ |
| 3. Đặt và thanh toán | 20–23 · 4 | Đăng nhập khách → giỏ → địa chỉ giao tận nơi → voucher → chọn COD hoặc thanh toán online → tạo đơn. Hủy hoặc hết hạn thì trả lượng giữ |
| 4. Giao nhận | 24–26 · 3 | Admin xác nhận → nhập đơn vị vận chuyển & mã vận đơn (Đang giao) → Khách bấm Đã nhận được hàng (online) hoặc Admin xác nhận giao & thu COD → Hoàn tất & xuất hóa đơn |
| 5. Hậu mãi | 27–29 · 3 | Dùng hóa đơn để trả hàng, hoặc dùng serial để tra bảo hành → tiếp nhận → sửa → trả khách |
| 6. Trả góp | 30–33 · 4 | Xem số tiền theo kỳ trên trang sản phẩm → nhân viên lập hồ sơ riêng → quản trị viên duyệt → thu từng kỳ |

Luồng 6 tách từ trang chi tiết khi khách quan tâm trả góp. Khách không phải mua trả thẳng trước. Hợp đồng chưa tự tạo đơn web, giữ hàng, phát hành hóa đơn hoặc liên kết lịch trả với tài khoản khách. Không nhập lại hóa đơn đã thanh toán đủ vào hợp đồng. Luồng 5 chỉ phát sinh khi có nhu cầu, trả hàng và bảo hành là hai nhánh khác nhau.

## Kế hoạch refactor theo giai đoạn

| Giai đoạn | Thay đổi | Điều kiện hoàn thành |
|---|---|---|
| 1. Chốt phạm vi | Tập trung mua online và trả góp. Thu gọn phần quản trị theo thao tác bán hàng | Mỗi mục trong bảng có tác nhân, kết quả và điểm vào |
| 2. Tách khỏi quầy | Bỏ màn hình POS, QR và ca thu ngân. Dùng chung dịch vụ xuất hóa đơn, tách truy vấn hóa đơn. Giữ trả góp và hoàn hàng | Đơn web vẫn tạo hóa đơn. Nhân viên mở thẳng hồ sơ trả góp từ trang quản trị |
| 3. Thu gọn vận hành | Gỡ giao diện nhân sự, quản lý chi nhánh, luân chuyển kho, kiểm kê, kế toán, KPI, xuất Excel và bộ công cụ vận hành nâng cao | Còn tồn theo điểm bán, nhập hàng, tài khoản mẫu. Không cần dựng giao dịch POS để có dữ liệu demo mới |
| 4. Đơn giản hóa thanh toán và báo cáo | Giữ COD, trả tại cửa hàng và VNPAY Sandbox. Có thể dùng mô phỏng khi chưa có khóa. Bỏ đối soát và hoàn tiền qua cổng. Giữ tổng doanh thu online sau hoàn | Có thể chạy bài demo không cần khóa ngân hàng. Các hóa đơn quầy cũ không được tính vào doanh thu online |
| 5. Nghiệm thu | Build, kiểm tra trang và quyền, sau đó diễn tập đủ vòng đời trên dữ liệu thử | Xác nhận đơn và tồn khớp, chỉ xuất một hóa đơn, thu kỳ không lặp. Phần chưa thao tác thực tế được ghi trong bảng kiểm riêng |

## Đối chiếu với 87 mục trước đây

| Mã cũ | Quyết định |
|---|---|
| 01–06 | Gộp hồ sơ và đổi mật khẩu, giữ xác thực của hai giao diện |
| 07–08 | Bỏ màn hình quản lý chi nhánh và nhân sự. Dùng sẵn điểm bán và người dùng mẫu |
| 09–17 | Tập trung sửa sản phẩm tại danh mục, gộp thao tác quản lý ưu đãi, voucher và banner |
| 18–23 | Giữ nhà cung cấp, nhập kho, tồn và truy vết serial |
| 24–28 | Bỏ điều chuyển và kiểm kê |
| 29–45 | Giữ mua sắm, đặt đơn và giao nhận. Tách ước tính trả góp sang luồng 6. Thanh toán online qua VNPAY Sandbox hoặc mô phỏng |
| 46–52 | Gộp thông báo thanh toán từ VNPAY (IPN) vào UC21. Bỏ ca làm việc và bán trực tiếp tại quầy |
| 53–56 | Giữ hóa đơn, hợp đồng, phê duyệt và thu kỳ |
| 57–68 | Gộp các thao tác trên phiếu trả, hồ sơ bảo hành và phiếu sửa |
| 69–79 | Bỏ nghiệp vụ kế toán, đối soát ngân hàng và công nợ. Hoàn tiền nội bộ thuộc quy trình trả |
| 80–87 | Rút về một trang doanh thu. Tra tồn nằm ở kho. Bỏ KPI, xuất file và màn hình kiểm toán |

Chênh lệch 53 mục bao gồm cả gộp lại cách đếm và gỡ tính năng. Để không mất lịch sử, giữ migration và bảng cũ trong database.

## Danh mục chi tiết

### Hỗ trợ · Tài khoản

| Mã | Tác nhân | Kết quả | Điểm vào tiêu biểu |
|---|---|---|---|
| UC01 | Khách | Đăng ký tài khoản | `/register` |
| UC02 | Khách | Đăng nhập và đăng xuất | `/customer/login` |
| UC03 | Khách | Cập nhật hồ sơ và đổi mật khẩu | `/account` |
| UC04 | Khách | Khôi phục mật khẩu qua email | `/customer/forgot-password` |
| UC05 | ADMIN, STAFF, WAREHOUSE | Đăng nhập và đăng xuất quản trị | `/login` |

### Luồng 1 · Chuẩn bị hàng để bán

| Mã | Tác nhân | Kết quả | Điểm vào tiêu biểu |
|---|---|---|---|
| UC06 | ADMIN | Quản lý danh mục | `/admin/catalog/categories` |
| UC07 | ADMIN | Quản lý thương hiệu | `/admin/catalog/brands` |
| UC08 | ADMIN | Quản lý sản phẩm, thông số, giá, ảnh và trạng thái bán | `/admin/catalog/products` |
| UC09 | ADMIN, WAREHOUSE | Quản lý nhà cung cấp | `/inventory/suppliers` |
| UC10 | ADMIN, WAREHOUSE | Nhập hàng, ghi chứng từ, xác nhận giao nhận và cộng tồn | `/inventory/receipts` |
| UC11 | ADMIN, WAREHOUSE, STAFF (tra serial) | Tra tồn, số lượng có thể bán và lịch sử serial | `/inventory/stock` |
| UC12 | ADMIN | Tạo, duyệt và dừng ưu đãi sản phẩm theo thời gian | `/marketing/campaigns` |
| UC13 | ADMIN | Quản lý mã giảm giá và điều kiện sử dụng | `/marketing/vouchers` |
| UC14 | ADMIN | Quản lý banner trang chủ | `/marketing/banners` |

### Luồng 2 · Chọn sản phẩm

| Mã | Tác nhân | Kết quả | Điểm vào tiêu biểu |
|---|---|---|---|
| UC15 | Người mua | Xem trang chủ và ưu đãi | `/` |
| UC16 | Người mua | Tìm, lọc theo danh mục, hãng, giá và sắp xếp | `/products` |
| UC17 | Người mua | Xem chi tiết, giá và tồn tại điểm bán | `/products/{id}` |
| UC18 | Người mua | So sánh sản phẩm theo thông số và giá | `/products/compare` |
| UC19 | Người mua | Quản lý giỏ hàng theo phiên | `/cart` |

### Luồng 3 · Đặt hàng và thanh toán

| Mã | Tác nhân | Kết quả | Điểm vào tiêu biểu |
|---|---|---|---|
| UC20 | Người mua | Nhập thông tin, áp mã, chọn cách nhận và đặt đơn có giữ hàng | `/checkout` |
| UC21 | Người mua, VNPAY Sandbox | Chọn COD, trả tại cửa hàng hoặc thanh toán qua VNPAY Sandbox. Có thể dùng mô phỏng khi demo ngoại tuyến | `/checkout/pay/{orderCode}` |
| UC22 | Người mua | Theo dõi đơn theo phiên khách hoặc lịch sử tài khoản | `/account/orders` |
| UC23 | Người mua, STAFF, ADMIN, hệ thống | Hủy đơn hoặc xử lý hết hạn và nhả hàng | `OrderLifecycleService` |

### Luồng 4 · Xử lý và giao nhận

| Mã | Tác nhân | Kết quả | Điểm vào tiêu biểu |
|---|---|---|---|
| UC24 | STAFF, ADMIN | Kiểm tra và xác nhận đơn theo điểm bán | `/staff/orders` |
| UC25 | STAFF, ADMIN | Giao tận nơi hoặc chuẩn bị hàng tại điểm nhận, xác nhận bàn giao và thu tiền còn thiếu | `/staff/orders/{id}/transition` |
| UC26 | STAFF, ADMIN, hệ thống | Xuất hóa đơn khi hoàn tất, cho tra cứu và in | `/pos/invoices` |

### Luồng 5 · Hậu mãi

| Mã | Tác nhân | Kết quả | Điểm vào tiêu biểu |
|---|---|---|---|
| UC27 | STAFF, ADMIN | Trả hàng, ghi nhận hoàn tiền và cập nhật tồn. Chỉ ADMIN được hủy hóa đơn đủ điều kiện | `/pos/returns` |
| UC28 | Hệ thống, người mua | Cấp và tra bảo hành theo serial hoặc tài khoản | `/warranty` |
| UC29 | STAFF, ADMIN, người mua | Tiếp nhận máy, xử lý sửa chữa, theo dõi và trả máy | `/staff/warranty/tickets` |

### Luồng 6 · Trả góp có nhân viên hỗ trợ

| Mã | Tác nhân | Kết quả | Điểm vào tiêu biểu |
|---|---|---|---|
| UC30 | Người mua | Tính thử số tiền trả trước và số tiền mỗi tháng theo gói | `/products/installment-preview` |
| UC31 | STAFF, ADMIN | Lập và tra hồ sơ trả góp | `/pos/installments` |
| UC32 | ADMIN | Duyệt hoặc từ chối hồ sơ | `/pos/installments/{id}/approve` |
| UC33 | STAFF, ADMIN | Ghi nhận thu tiền theo kỳ và theo dõi dư nợ | `/pos/installments/{id}/schedules/{sid}/pay` |

### Hỗ trợ · Theo dõi kết quả

| Mã | Tác nhân | Kết quả | Điểm vào tiêu biểu |
|---|---|---|---|
| UC34 | ADMIN | Xem tổng đơn online hoàn tất, tiền hóa đơn, tiền đã hoàn và doanh thu sau hoàn | `/admin` |

## Ranh giới khi bảo vệ

VNPAY Sandbox là cổng thử nghiệm. Chỉ ghi nhận thanh toán sau khi kiểm tra thông báo IPN. Trang trả kết quả chỉ đọc trạng thái. Không có chức năng đối soát hay gửi yêu cầu hoàn tiền sang VNPAY. Tách riêng COD và khoản thu trả góp. Người bán cập nhật tình trạng giao thủ công. Không thu tiền thật, không kết nối đơn vị vận chuyển hay công ty tín dụng. Có trả hàng, chưa có quy trình đổi máy bù chênh lệch. Quên mật khẩu cần SMTP. Không dùng dữ liệu cá nhân hay chuyển tiền thật khi demo.
