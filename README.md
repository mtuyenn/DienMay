# Thế Giới Điện Máy — Website Thương Mại Điện Tử B2C

Hệ thống website thương mại điện tử bán lẻ điện máy, điện tử, điện lạnh và đồ gia dụng chính hãng (**Thế Giới Điện Máy**), xây dựng bằng **Java 21**, **Spring Boot 3.5.16**, **Thymeleaf**, **Spring Security 6** và **MySQL 8.4** (quản lý lược đồ bằng **Flyway** `V1`–`V5`).

Hệ thống hỗ trợ trọn vẹn hành trình mua sắm trực tuyến, thanh toán COD / **VNPAY Sandbox**, **mua trả góp đóng kỳ trực tuyến**, **tích điểm – đổi quà & ví voucher cá nhân**, **giao hàng nội bộ (`SHIPPER`)**, **bảo hành điện tử theo Serial/IMEI** và **quản trị khuyến mãi Flash Sale đối chiếu giá vốn nhập kho**.

---

## Mục lục

1. [Tính năng chính](#1-tính-năng-chính)
2. [Công nghệ sử dụng](#2-công-nghệ-sử-dụng)
3. [Cài đặt và khởi chạy nhanh](#3-cài-đặt-và-khởi-chạy-nhanh)
4. [Tài khoản đăng nhập mẫu](#4-tài-khoản-đăng-nhập-mẫu)
5. [Hướng dẫn sử dụng theo vai trò](#5-hướng-dẫn-sử-dụng-theo-vai-trò)
   - [5.1. Khách hàng (CUSTOMER)](#51-khách-hàng-customer)
   - [5.2. Nhân viên giao hàng (SHIPPER)](#52-nhân-viên-giao-hàng-shipper)
   - [5.3. Quản trị viên (ADMIN)](#53-quản-trị-viên-admin)
6. [Cấu hình thanh toán VNPAY Sandbox](#6-cấu-hình-thanh-toán-vnpay-sandbox)
7. [Cơ sở dữ liệu và MySQL Workbench](#7-cơ-sở-dữ-liệu-và-mysql-workbench)
8. [Kiểm thử tự động](#8-kiểm-thử-tự-động)
9. [Tài liệu kỹ thuật chi tiết](#9-tài-liệu-kỹ-thuật-chi-tiết)

---

## 1. Tính năng chính

### Gian hàng khách hàng (Storefront)
- **Trang chủ & Khuyến mãi online (`/`):** Giao diện tông màu Ngọc trai đồng nhất, Mega-Menu theo nhóm ngành hàng, Banner động, đồng hồ đếm ngược Flash Sale, bộ lọc **`⚡ Flash Sale`** & **`🔥 Giảm 50% Đồ Gia Dụng`** kèm thanh tiến độ suất ưu đãi còn lại (`Còn X/Y Suất`), khu vực **Deal đẹp có hạn** và mục **Tin tức & Chương trình Khuyến mãi**.
- **Tìm kiếm, Lọc đa tiêu chí & So sánh (`/products`, `/products/compare`):** Tìm theo tên/SKU, lọc theo 10 ngành hàng, thương hiệu, khoảng giá, sắp xếp và **so sánh song song thông số kỹ thuật** giữa nhiều sản phẩm.
- **Giỏ hàng, Mua ngay & Địa chỉ hành chính 2 cấp (`/cart`, `/checkout`):** Hỗ trợ cả **Thêm vào giỏ hàng** lẫn **Mua ngay** tách riêng không ảnh hưởng giỏ; chọn địa chỉ chuẩn **34 Tỉnh/Thành phố & 3.321 Phường/Xã**; bắt buộc đăng nhập trước khi đặt hàng để bảo vệ lịch sử đơn và quyền lợi bảo hành.
- **Thanh toán đa phương thức & Trả góp trực tuyến:**
  - **COD** (thanh toán tiền mặt khi nhận hàng) và **VNPAY Sandbox** (ký số HMAC-SHA512 + xử lý IPN).
  - **Mua Trả góp trực tuyến (`/account/installments`):** Đăng ký kỳ hạn 3–12 tháng ngay trên trang chi tiết sản phẩm; đóng khoản **trả trước** và **từng kỳ hàng tháng** trực tiếp qua VNPAY.
- **Tích điểm, Đổi quà & Ví Voucher cá nhân (`/account/points`):** Tự động cộng **1 điểm / 1.000đ** sau giảm giá khi đơn online hoàn tất; đổi 13 vật phẩm gia dụng (giao tận nơi miễn phí hoặc nhận tại cửa hàng) hoặc đổi điểm lấy **Voucher giảm 10% / 20% / 30%** (tiền tố `LP-`) dùng trực tiếp tại trang thanh toán.
- **Bảo hành điện tử Serial/IMEI & Blog khuyến mãi (`/warranty`, `/tin-tuc`):** Tra cứu thời hạn bảo hành công khai theo mã Serial/IMEI, theo dõi tiến độ phiếu sửa chữa (`/warranty/track`) và đọc bài viết khuyến mãi kèm mã Voucher sao chép một chạm.

### Phân hệ Giao hàng (SHIPPER — `/delivery`)
- Xem hàng đợi đơn đã xác nhận (`CONFIRMED`) kèm kho lấy hàng và thông tin người nhận.
- Nhận giao đơn (`SHIPPING`, tự sinh mã `GH-<mã đơn>`, khóa chống nhận trùng đồng thời).
- Xác nhận hoàn thành giao hàng, nhập tiền mặt thực thu với đơn COD (tự tính tiền thối), tự động xuất hóa đơn, cập nhật kho/Serial, kích hoạt bảo hành và cộng điểm thưởng trong cùng một giao dịch.

### Phân hệ Quản trị viên (ADMIN — `/staff`)
- **Danh mục & Sản phẩm (`/catalog/**`):** Quản lý danh mục, thương hiệu, sản phẩm, ảnh và bảng thông số kỹ thuật.
- **Kho hàng & Serial/IMEI (`/inventory/**`):** Quản lý nhà cung cấp, lập phiếu nhập hàng ghi nhận **giá vốn nhập kho**, chứng từ ảnh và danh sách số Serial/IMEI, theo dõi tồn kho và vòng đời từng mã Serial.
- **Đơn hàng, Hóa đơn, Đổi trả & Trả góp (`/staff/orders`, `/pos/**`):** Xác nhận đơn hàng, theo dõi tiến độ giao vận & lịch sử trạng thái, quản lý hóa đơn, xử lý trả hàng/hoàn tiền và xét duyệt hợp đồng trả góp.
- **Bảo hành & Đổi quà thành viên (`/staff/warranty`, `/admin/rewards`):** Tiếp nhận – sửa chữa – in phiếu bảo hành; quản lý danh mục quà tặng/voucher đổi điểm và xử lý giao quà cho khách.
- **Marketing tập trung (`/marketing/**`):**
  - **Chiến dịch Flash Sale (`/marketing/campaigns`):** Lọc sản phẩm theo từng mảng ngành hàng, chọn hàng loạt bằng checkbox, nhập **phần trăm giảm (`%`)**, tự động đối chiếu **giá vốn nhập kho** và cảnh báo đỏ nếu giá bán thấp hơn giá vốn.
  - **Mã giảm giá (`/marketing/vouchers`):** Phát hành mã giảm tiền mặt hoặc giảm `%` có mức giảm tối đa, đơn tối thiểu, giới hạn lượt dùng (nạp sẵn `TGDM500K` và `GIADUNG50`).
  - **Banner động (`/marketing/banners`):** Tải ảnh, chỉnh nội dung và bật/tắt hiển thị trên trang chủ.

---

## 2. Công nghệ sử dụng

| Thành phần | Công nghệ / Phiên bản |
|---|---|
| Ngôn ngữ & Back-end | Java 21, Spring Boot 3.5.16 (Web MVC, Data JPA, Security 6, Validation, Mail, Actuator) |
| Giao diện (Front-end) | Thymeleaf, Bootstrap 5.3.3, HTML5, CSS3 (tông nền Ngọc trai), JavaScript |
| Cơ sở dữ liệu | MySQL 8.4, Flyway (`V1__init_schema.sql` → `V5__loyalty_vouchers.sql`) |
| Thanh toán trực tuyến | VNPAY Sandbox (HMAC-SHA512, Return URL & IPN) |
| Kiểm thử & Kiến trúc | JUnit 5, Mockito, Spring MockMvc, Testcontainers, ArchUnit, JaCoCo, Node test runner |

---

## 3. Cài đặt và khởi chạy nhanh

Ứng dụng lắng nghe mặc định tại **`http://127.0.0.1:8081`** và MySQL demo tại **`127.0.0.1:3307`** (database `dienmay_demo`).

### Cách 1: Chạy bằng Docker Compose (Khuyên dùng trên mọi máy)

**Yêu cầu:** Đã cài Docker Desktop (Docker Compose v2), trống 2 cổng `8081` và `3307`.

1. Sao chép file cấu hình mẫu [`.env.demo.example`](.env.demo.example) thành `.env.demo`:
   ```powershell
   Copy-Item .env.demo.example .env.demo
   ```
2. Mở `.env.demo` và tự điền 3 mật khẩu khác nhau cho `MYSQL_ROOT_PASSWORD`, `DB_PASSWORD`, `FLYWAY_PASSWORD` (giữ nguyên `APP_PROFILE=demo` và `DEMO_SEED=true`).
3. Khởi động toàn bộ MySQL + Spring Boot và tự nạp dữ liệu mẫu:
   ```powershell
   docker compose --env-file .env.demo up --build -d --wait --wait-timeout 600
   ```
4. Mở trình duyệt truy cập:
   - Trang chủ cửa hàng: **http://127.0.0.1:8081/**
   - Kiểm tra trạng thái sống: **http://127.0.0.1:8081/actuator/health** (trả về `UP`)
5. Dừng hệ thống (dữ liệu vẫn được giữ trên volume):
   ```powershell
   docker compose --env-file .env.demo stop
   ```

### Cách 2: Chạy trực tiếp trên Windows với bộ script cục bộ (`.env.local-demo`)

Nếu máy bạn đã cài bộ chạy cục bộ `.env.local-demo` (Java + Maven + MySQL 8.4 portable):

```powershell
# Khởi động (tự build JAR, bật MySQL cổng 3307, chạy Flyway và bật web cổng 8081)
.env.local-demo\start.cmd

# Dừng ứng dụng và MySQL (giữ nguyên dữ liệu)
.env.local-demo\stop.cmd
```

> **Lưu ý khi vừa cập nhật code giao diện (CSS/JS):** Nhấn **`Ctrl + F5`** trên trình duyệt để xóa cache cũ.

---

## 4. Tài khoản đăng nhập mẫu

Khi chạy với profile `demo` (`DEMO_SEED=true`), hệ thống tự nạp sẵn 80 sản phẩm thuộc 10 ngành hàng, 23 deal Flash Sale/Giảm 50% Đồ Gia Dụng, 2 mã Voucher (`TGDM500K`, `GIADUNG50`), 13 quà tặng, 3 voucher đổi điểm và các tài khoản mẫu sau:

| Vai trò | Trang đăng nhập | Tên đăng nhập / Email | Mật khẩu |
|---|---|---|---|
| **Quản trị viên (`ADMIN`)** | [`/login`](http://127.0.0.1:8081/login) | `admin` | `Admin@123` |
| **Nhân viên giao hàng (`SHIPPER`)** | [`/login`](http://127.0.0.1:8081/login) | `giaohang` | `GiaoHang@123` |
| **Khách hàng (`CUSTOMER`)** | [`/customer/login`](http://127.0.0.1:8081/customer/login) | `khach1@dienmay.example.test` *(đến `khach5@...`)* | `Customer@123` |

> Hai chuỗi bảo mật **Khách hàng** và **Nhân viên/Admin** tách biệt hoàn toàn — bạn có thể mở 2 tab trên cùng một trình duyệt để vừa đóng vai khách hàng vừa thao tác quản trị mà không bị đăng xuất lẫn nhau.

---

## 5. Hướng dẫn sử dụng theo vai trò

### 5.1. Khách hàng (`CUSTOMER`)

1. **Tìm kiếm, săn Flash Sale & So sánh sản phẩm**
   - Tại [Trang chủ](http://127.0.0.1:8081/), lọc nhanh các sản phẩm giảm giá qua tab **`⚡ Flash Sale`**, **`🔥 Giảm 50% Đồ Gia Dụng`** hoặc theo từng ngành hàng.
   - Mở [`/products`](http://127.0.0.1:8081/products) để lọc theo danh mục, thương hiệu, khoảng giá và sắp xếp.
   - Tích ô **So sánh** trên 2–3 sản phẩm để đối chiếu song song thông số kỹ thuật tại [`/products/compare`](http://127.0.0.1:8081/products/compare).
   - Xem chương trình ưu đãi và cẩm nang chọn mua tại [`/tin-tuc`](http://127.0.0.1:8081/tin-tuc) (có nút **Sao chép mã** Voucher một chạm).

2. **Đặt hàng (Giỏ hàng / Mua ngay) & Áp dụng Voucher**
   - Chọn **Thêm vào giỏ hàng** (quản lý tại [`/cart`](http://127.0.0.1:8081/cart)) hoặc bấm **Mua ngay** trực tiếp trên trang chi tiết sản phẩm (tách riêng, không xóa giỏ hàng hiện tại).
   - Đăng nhập tài khoản khách tại [`/customer/login`](http://127.0.0.1:8081/customer/login) (hoặc đăng ký mới tại [`/register`](http://127.0.0.1:8081/register)).
   - Tại trang đặt hàng [`/checkout`](http://127.0.0.1:8081/checkout): chọn **Tỉnh/Thành phố → Phường/Xã** và nhập số nhà/tên đường; nhập mã chương trình (ví dụ `TGDM500K` cho đơn từ 5 triệu hoặc `GIADUNG50` cho đơn từ 1 triệu) hoặc chọn một mã trong **Voucher trong tài khoản của tôi** *(mỗi đơn dùng tối đa 1 mã)*.
   - Chọn **COD** hoặc **Thanh toán trực tuyến (VNPAY)** rồi xác nhận đặt hàng.

3. **Theo dõi đơn hàng & Xác nhận nhận hàng**
   - Mở **Tài khoản → Đơn hàng của tôi** ([`/orders`](http://127.0.0.1:8081/orders)) hoặc tra cứu nhanh tại [`/order-lookup`](http://127.0.0.1:8081/order-lookup) để xem mã vận đơn và dòng thời gian trạng thái (Timeline).
   - Có thể tự hủy đơn khi đơn chưa bàn giao giao hàng; với đơn thanh toán online đang giao, khách có thể bấm **Đã nhận được hàng** để hoàn tất đơn.

4. **Mua Trả góp trực tuyến & Đóng tiền từng kỳ qua VNPAY**
   - Tại trang chi tiết sản phẩm (`/products/{id}`), chọn gói trả góp phù hợp (kỳ hạn 3–12 tháng, mức trả trước) và gửi hồ sơ đăng ký.
   - Sau khi Admin duyệt, mở [`/account/installments`](http://127.0.0.1:8081/account/installments) và bấm **Đóng qua VNPAY** để thanh toán khoản **trả trước** và **từng kỳ hàng tháng**.

5. **Tích điểm, Đổi quà & Ví Voucher cá nhân**
   - Mỗi đơn online hoàn tất được cộng **1 điểm / 1.000đ** sau giảm giá.
   - Mở [`/account/points`](http://127.0.0.1:8081/account/points) để xem số dư điểm, lịch sử cộng/trừ, đổi quà vật phẩm (13 mẫu gia dụng bếp) hoặc đổi **Voucher 10% (4.000 điểm), 20% (12.000 điểm), 30% (40.000 điểm)** dùng ngay trong 30 ngày.

6. **Tra cứu Bảo hành điện tử theo Serial/IMEI**
   - Nhập số Serial/IMEI tại [`/warranty`](http://127.0.0.1:8081/warranty) (hoặc khung tra cứu cuối trang chủ) để kiểm tra thời hạn bảo hành; theo dõi tiến độ sửa chữa tại [`/warranty/track`](http://127.0.0.1:8081/warranty/track) hoặc xem danh sách thiết bị đã mua tại [`/account/warranties`](http://127.0.0.1:8081/account/warranties).

---

### 5.2. Nhân viên giao hàng (`SHIPPER`)

1. Đăng nhập tại [`/login`](http://127.0.0.1:8081/login) bằng tài khoản `giaohang` / `GiaoHang@123` → hệ thống tự chuyển đến [`/delivery`](http://127.0.0.1:8081/delivery).
2. Ở tab **Chờ nhận giao**, mở chi tiết đơn đã được Admin xác nhận (`CONFIRMED`), kiểm tra kho lấy hàng, địa chỉ và danh sách sản phẩm, sau đó bấm **Nhận giao đơn này** (đơn chuyển sang `SHIPPING` và vào mục **Đang giao của tôi**).
3. Khi giao hàng thành công cho khách, bấm **Hoàn thành giao hàng** *(nếu là đơn COD, nhập số tiền mặt thực nhận từ khách — hệ thống tự tính tiền thối; đơn online không thu thêm tiền)*.
4. Hệ thống tự động hoàn tất đơn, xuất hóa đơn, trừ kho/Serial, kích hoạt bảo hành điện tử và cộng điểm thưởng cho khách hàng.

---

### 5.3. Quản trị viên (`ADMIN`)

Đăng nhập tại [`/login`](http://127.0.0.1:8081/login) bằng tài khoản `admin` / `Admin@123` để mở trung tâm điều hành [`/staff`](http://127.0.0.1:8081/staff):

- **Quản lý Danh mục, Thương hiệu & Sản phẩm:** [`/catalog/categories`](http://127.0.0.1:8081/catalog/categories), [`/catalog/brands`](http://127.0.0.1:8081/catalog/brands), [`/catalog/products`](http://127.0.0.1:8081/catalog/products).
- **Quản lý Kho, Phiếu nhập hàng & Serial/IMEI:** [`/inventory/suppliers`](http://127.0.0.1:8081/inventory/suppliers), [`/inventory/receipts`](http://127.0.0.1:8081/inventory/receipts) (nhập hàng ghi nhận giá vốn, chứng từ ảnh và mã Serial), [`/inventory/stock`](http://127.0.0.1:8081/inventory/stock), [`/inventory/serials`](http://127.0.0.1:8081/inventory/serials).
- **Xử lý Đơn hàng:** [`/staff/orders`](http://127.0.0.1:8081/staff/orders) — bấm **Xác nhận đơn hàng** để chuyển đơn sang hàng đợi giao hàng của `SHIPPER` và theo dõi lịch sử giao vận.
- **Hóa đơn, Trả hàng & Duyệt Trả góp:** [`/pos/invoices`](http://127.0.0.1:8081/pos/invoices), [`/pos/returns`](http://127.0.0.1:8081/pos/returns), [`/pos/installments`](http://127.0.0.1:8081/pos/installments).
- **Bảo hành điện tử:** [`/staff/warranty`](http://127.0.0.1:8081/staff/warranty) — tiếp nhận máy, cập nhật tiến độ sửa chữa, đính kèm ảnh và in phiếu bảo hành.
- **Đổi quà thành viên:** [`/admin/rewards`](http://127.0.0.1:8081/admin/rewards) — thêm/sửa/ẩn quà vật phẩm hoặc voucher đổi điểm, bổ sung tồn quà và cập nhật vận đơn giao quà.
- **Chiến dịch Flash Sale & Khuyến mãi:** [`/marketing/campaigns`](http://127.0.0.1:8081/marketing/campaigns) — lọc sản phẩm theo mảng ngành hàng, tích chọn nhiều sản phẩm, nhập `%` giảm (có nút `-10%` đến `-50%`), kiểm tra cảnh báo đỏ nếu thấp hơn giá vốn nhập kho và bật duyệt hiển thị ngay.
- **Mã giảm giá & Banner trang chủ:** [`/marketing/vouchers`](http://127.0.0.1:8081/marketing/vouchers) và [`/marketing/banners`](http://127.0.0.1:8081/marketing/banners).

---

## 6. Cấu hình thanh toán VNPAY Sandbox

- **Với bản chạy JAR cục bộ (`.env.local-demo`):**
  1. Sao chép [`.env.vnpay.example`](.env.vnpay.example) thành `.env.vnpay` *(file `.env.vnpay` đã nằm trong `.gitignore`, tuyệt đối không push khóa thật lên Git)*.
  2. Điền thông tin Sandbox của bạn:
     ```properties
     app.order.online-payment-mode=VNPAY_SANDBOX
     app.order.vnpay.tmn-code=<TMN_CODE_CUA_BAN>
     app.order.vnpay.hash-secret=<HASH_SECRET_CUA_BAN>
     app.order.vnpay.return-url=http://127.0.0.1:8081/checkout/pay/vnpay/return
     ```
  3. Khởi động lại ứng dụng (`.env.local-demo\stop.cmd` rồi `.env.local-demo\start.cmd`).
- **Với Docker Compose:** điền trực tiếp các biến `ONLINE_PAYMENT_MODE=VNPAY_SANDBOX`, `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET`, `VNPAY_RETURN_URL` vào `.env.demo` rồi chạy lại `docker compose --env-file .env.demo up -d --build app`.
- Chỉ sử dụng thông tin thẻ ngân hàng thử nghiệm do VNPAY Sandbox cung cấp (ví dụ ngân hàng NCB). Xem thêm chi tiết tại [`docs/demo.md`](docs/demo.md#vnpay-sandbox).

---

## 7. Cơ sở dữ liệu và MySQL Workbench

- Lược đồ quản lý tuần tự qua 5 bản migration Flyway trong [`src/main/resources/db/migration/`](src/main/resources/db/migration/):
  - `V1__init_schema.sql`: 43 bảng cốt lõi (danh mục, kho, serial, đơn hàng, thanh toán, hóa đơn, trả hàng, trả góp, bảo hành, marketing) và 2 trigger hóa đơn.
  - `V2__loyalty_rewards.sql` & `V3__reward_photos_and_delivery.sql`: hệ thống điểm thưởng, 13 quà tặng, ảnh và giao quà.
  - `V4__delivery_staff.sql`: vai trò nhân viên giao hàng (`SHIPPER`) và gán người giao đơn.
  - `V5__loyalty_vouchers.sql`: voucher đổi điểm cá nhân (`10%`, `20%`, `30%`).
- Kết nối bằng **MySQL Workbench**: Host `127.0.0.1`, Port `3307`, Schema `dienmay_demo`.
  - Bản chạy `.env.local-demo`: user `root`, mật khẩu xem trong `.env.local-demo/db-local.json`.
  - Bản chạy Docker Compose: dùng `DB_USER` / `DB_PASSWORD` trong `.env.demo`.
  - Có sẵn tập lệnh tra cứu nhanh chỉ đọc tại [`docs/xem-du-lieu.sql`](docs/xem-du-lieu.sql).

---

## 8. Kiểm thử tự động

Chạy toàn bộ bộ kiểm thử đơn vị và kiểm thử kiến trúc (JUnit 5 + Spring MockMvc + ArchUnit):

```powershell
# Dùng Maven Wrapper
.\mvnw.cmd test

# Hoặc dùng Maven đã cài trên máy
mvn -B -ntp test
```

Chạy kiểm thử tích hợp với MySQL Testcontainers (yêu cầu Docker đang bật):

```powershell
.\mvnw.cmd verify
```

---

## 9. Tài liệu kỹ thuật chi tiết

- [Tổng quan 34 Use Case và các luồng chính](docs/use-cases.md)
- [Kiến trúc hệ thống, quy tắc và giới hạn](docs/kien-truc.md)
- [Hướng dẫn chạy demo, VNPAY Sandbox và MySQL Workbench](docs/demo.md)
- [Mua ngay, tích điểm và đổi quà thành viên](docs/loyalty.md)
- [Đổi điểm lấy voucher 10%/20%/30% và quy tắc 1 mã mỗi đơn](docs/loyalty-vouchers.md)
- [Địa chỉ hành chính 2 cấp Việt Nam (34 tỉnh/thành – 3.321 phường/xã)](docs/vietnam-addresses.md)
- [Quy trình Nhân viên giao hàng (SHIPPER)](docs/delivery.md)
- [Hướng dẫn kiểm tra trước buổi thuyết trình](docs/testing.md)
- [Cấu hình vận hành cục bộ](docs/operations.md)
