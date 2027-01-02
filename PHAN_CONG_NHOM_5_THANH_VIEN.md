# PHÂN CÔNG BÁO CÁO CHO NHÓM 5 THÀNH VIÊN

**Bản cập nhật:** 02/01/2027, theo website hiện tại; đã bổ sung mua ngay độc lập, địa chỉ Việt Nam, tích điểm, đổi quà, giao quà và trang nhân viên giao hàng.

**Đề tài:** Xây dựng website thương mại điện tử bán điện máy.

**Tên báo cáo đề xuất:** Thế Giới Điện Máy.

**Cách chia:** 5 chương, mỗi thành viên chịu trách nhiệm trọn vẹn một chương, từ nội dung, hình minh họa, kiểm chứng chức năng đến slide và thuyết trình.

Thay tên “Thành viên 1–5” và MSSV bằng thông tin của nhóm. Đây là kế hoạch công việc, không phải xác nhận ai đã viết phần code có sẵn. Tỷ lệ 20% mỗi người là dự kiến và được điều chỉnh theo đóng góp thực tế.

## 1. Bố cục và người phụ trách

Bố cục được sắp lại theo project để mỗi người có một phần riêng, không giữ cách chia tiểu mục đan xen của bản phân công trước. Báo cáo mẫu của giảng viên dùng để tham khảo cách trình bày và mức độ phân tích.

| Thành viên | Phần phụ trách độc lập | Phạm vi chính | Tỷ lệ dự kiến |
|---|---|---|---|
| Thành viên 1 | **Chương 1. Tổng quan đề tài, kiến trúc và tài khoản** | Mục tiêu, B2C, công nghệ, cấu trúc hệ thống, tài khoản, phân quyền, môi trường chạy | 20% |
| Thành viên 2 | **Chương 2. Quản lý hàng hóa và trải nghiệm mua sắm** | Sản phẩm, kho, serial, tìm kiếm, lọc, so sánh và giỏ hàng | 20% |
| Thành viên 3 | **Chương 3. Đặt hàng, thanh toán và giao nhận** | Mua ngay, checkout, địa chỉ giao hàng, giữ tồn, thanh toán, vận chuyển, hóa đơn và doanh thu | 20% |
| Thành viên 4 | **Chương 4. Marketing, tích điểm và đổi quà thành viên** | Khách hàng mục tiêu, SWOT, ưu đãi, voucher, nội dung, chính sách điểm, danh mục quà và toàn bộ quy trình giao quà | 20% |
| Thành viên 5 | **Chương 5. Trả góp, hậu mãi và chăm sóc khách hàng** | Hồ sơ trả góp, lịch thu, trả hàng, khoản hoàn nội bộ, bảo hành và phiếu sửa | 20% |
| **Tổng** | **5 chương / 5 người** | | **100%** |

**Một người viết toàn bộ chương của mình.** Không có mục “người này viết bản đầu, người kia bổ sung” hoặc yêu cầu nhận nội dung từ thành viên khác mới được bắt đầu.

Mỗi chương có phân tích yêu cầu, chính sách/quy trình thuộc phạm vi mình, giao diện, dữ liệu liên quan, minh chứng kiểm thử và nhận xét cuối chương. Không dành riêng một chương kiểm thử để một người phải chờ bốn người còn lại. Bố cục gồm 5 chương, không ép thành 7 chương của báo cáo mẫu.

Phần kết luận chung nằm cuối báo cáo, ngoài 5 chương; Thành viên 1 viết ngắn dựa trên phạm vi project. Thành viên 1 cũng làm bìa, lời cảm ơn, bảng phân công, mục lục và ghép định dạng bản cuối. Từng người tự hoàn thiện nội dung và nguồn tham khảo trước khi nộp, người ghép chỉ thực hiện việc ghép và chuẩn hóa trình bày.

## 2. Thành viên 1: Chương 1 - Tổng quan đề tài, kiến trúc và tài khoản

**Phụ trách duy nhất:** Thành viên 1.

### 2.1. Bố cục chương cần viết

- **1.1. Lý do chọn đề tài:** nhu cầu mua điện máy trực tuyến, các khó khăn khi xem thông số, mua hàng giá trị cao và theo dõi dịch vụ.
- **1.2. Mục tiêu, đối tượng và phạm vi:** cửa hàng B2C, khách hàng, quản trị viên; giới thiệu ngắn các nhóm chức năng của website.
- **1.3. Công nghệ và kiến trúc:** Java 21, Spring Boot MVC, Thymeleaf, Spring Security, JPA, MySQL, Flyway và Docker Compose; luồng trình duyệt → controller → service → repository → database.
- **1.4. Tổ chức mã nguồn và dữ liệu tổng thể:** nhóm module, sơ đồ use case tổng quan, quan hệ tổng quan giữa tài khoản, sản phẩm, đơn hàng, hóa đơn, bảo hành và điểm/quà. Chỉ trình bày tổng thể, không mô tả chi tiết từng quy trình ở chương khác.
- **1.5. Tài khoản và bảo mật truy cập:** đăng ký, đăng nhập khách, hồ sơ, đổi/quên mật khẩu, đăng nhập quản trị, phân quyền và quyền sở hữu dữ liệu. Mô tả địa chỉ mặc định trong hồ sơ theo tỉnh/thành → phường/xã → địa chỉ cụ thể; điền lại địa chỉ đã lưu, giữ địa chỉ cũ khi chưa sửa và xóa địa chỉ mặc định.
- **1.6. Môi trường chạy và dữ liệu thử nghiệm:** cách khởi động bản demo, cổng truy cập, dữ liệu mẫu, giới hạn SMTP và các cấu hình bên ngoài.
- **1.7. Đánh giá phần nền tảng:** điểm đạt được, hạn chế và hướng cải thiện.

### 2.2. Tài liệu và minh chứng tự chuẩn bị

- Một sơ đồ kiến trúc, một sơ đồ dữ liệu tổng quan và bảng phân quyền.
- Ảnh đăng ký, đăng nhập khách, hồ sơ có bộ chọn địa chỉ và đăng nhập quản trị.
- Hướng dẫn chạy demo và kết quả kiểm tra truy cập các nhóm trang.
- Kiểm tra đăng ký hợp lệ/không hợp lệ, sai mật khẩu, khách vào trang quản trị, trang yêu cầu đăng nhập và quyền xem dữ liệu riêng; lưu/sửa/xóa địa chỉ hồ sơ. Quên mật khẩu cần SMTP; ghi rõ nếu chưa kiểm chứng gửi email.

**Mã nguồn cần đọc:** [SecurityConfig](src/main/java/com/dienmay/config/SecurityConfig.java), [customer](src/main/java/com/dienmay/customer), [auth](src/main/java/com/dienmay/auth), [schema V1](src/main/resources/db/migration/V1__init_schema.sql), [Docker Compose](docker-compose.yml) và [Dockerfile](Dockerfile).

**Thuyết trình:** giới thiệu đề tài, mục tiêu, kiến trúc, tài khoản và phân quyền.

**Ranh giới nội dung:** chỉ giới thiệu tên các chức năng bán hàng, marketing và hậu mãi; toàn bộ mô tả giao diện và quy trình chi tiết của chúng thuộc các chương sau. Sơ đồ dữ liệu toàn hệ thống thuộc Chương 1; từng chương sau chỉ trình bày các thực thể và dữ liệu cần thiết cho nghiệp vụ của mình.

## 3. Thành viên 2: Chương 2 - Quản lý hàng hóa và trải nghiệm mua sắm

**Phụ trách duy nhất:** Thành viên 2.

### 3.1. Bố cục chương cần viết

- **2.1. Danh mục, thương hiệu và sản phẩm:** tạo/sửa thông tin, ảnh, thông số, giá và trạng thái bán.
- **2.2. Nguồn hàng và nhà cung cấp:** thông tin nhà cung cấp, vai trò của nguồn hàng trong vận hành cửa hàng.
- **2.3. Nhập hàng và serial:** phiếu nhập, chứng từ/chữ ký theo luồng hiện có, hoàn tất phiếu, ghi nhận serial và cập nhật tồn.
- **2.4. Quản lý tồn và khả năng bán:** phân biệt tồn thực tế, lượng giữ cho đơn và lượng có thể bán; minh họa cách tra tồn/lịch sử serial. Chỉ mô tả ý nghĩa số liệu, không viết lại cơ chế giữ/nhả hàng khi đặt đơn.
- **2.5. Khám phá sản phẩm:** điều hướng danh mục, danh sách, tìm kiếm, lọc, sắp xếp, chi tiết và thông số.
- **2.6. So sánh sản phẩm và giỏ hàng:** chọn sản phẩm, đối chiếu thông số, thêm/xóa/sửa số lượng giỏ. Nêu giỏ chưa giữ hàng; cơ chế giữ tồn khi đặt đơn thuộc Chương 3.
- **2.7. Lợi ích, hạn chế và cải thiện:** thuận tiện khi chọn hàng, minh bạch thông tin và khả năng mở rộng quản lý hàng hóa.

### 3.2. Tài liệu và minh chứng tự chuẩn bị

- Ảnh quản trị sản phẩm, nhà cung cấp, phiếu nhập, tồn và serial.
- Ảnh danh sách, bộ lọc, chi tiết, so sánh và giỏ hàng.
- Một sơ đồ nhập hàng → có tồn → hiển thị sản phẩm → thêm giỏ.
- Kiểm tra lọc đúng, sản phẩm ngừng bán, số lượng giỏ không hợp lệ, tồn trước/sau hoàn tất phiếu nhập và serial trùng bị từ chối.

**Mã nguồn cần đọc:** [catalog](src/main/java/com/dienmay/catalog), [storefront](src/main/java/com/dienmay/storefront), [inventory](src/main/java/com/dienmay/inventory), [giao diện storefront](src/main/resources/templates/storefront) và [giao diện kho](src/main/resources/templates/inventory).

**Thuyết trình:** quản lý nguồn hàng, sản phẩm, tìm kiếm, so sánh và giỏ hàng.

**Ranh giới nội dung:** dừng ở giỏ hàng. Mô tả toàn bộ chức năng Mua ngay, checkout, xử lý đơn, vận chuyển và hóa đơn thuộc Chương 3; cấu hình Flash Sale, voucher, banner và nội dung tin tức thuộc Chương 4. Tồn quà đổi điểm thuộc Chương 4, không gộp với kho hàng bán.

## 4. Thành viên 3: Chương 3 - Đặt hàng, thanh toán và giao nhận

**Phụ trách duy nhất:** Thành viên 3.

### 4.1. Bố cục chương cần viết

- **3.1. Hai cách đặt hàng:** từ giỏ sang checkout và Mua ngay với sản phẩm/số lượng/màu đã chọn. Mua ngay không thêm sản phẩm vào giỏ, không lấy các sản phẩm khác trong giỏ và không xóa giỏ sau khi đặt thành công; lựa chọn được giữ qua bước đăng nhập.
- **3.2. Địa chỉ, giữ tồn và vòng đời đơn:** chọn tỉnh/thành → phường/xã → địa chỉ cụ thể; đổi tỉnh phải chọn lại phường/xã, máy chủ kiểm tra quan hệ địa phương. Mô tả kiểm tra đủ hàng, giữ hàng khi đặt thành công, mặc định 15 phút chờ thanh toán online và 24 giờ chờ xác nhận, hủy/hết hạn thì giải phóng lượng giữ. Trình bày nhánh giao tận nơi đang dùng trên website.
- **3.3. Thanh toán đơn:** COD, mô phỏng demo và VNPAY Sandbox theo cấu hình; mô tả kết quả thành công/thất bại/chờ xác nhận và tránh ghi nhận lặp.
- **3.4. Admin xác nhận và nhân viên giao hàng xử lý:** admin xác nhận để đơn xuất hiện ở hàng đợi `/delivery`; nhân viên `SHIPPER` nhận giao, theo dõi đơn của mình và hoàn tất sau khi giao/thu COD. Trình bày phân công quyền, người giao gắn trên đơn, chống hai người nhận cùng đơn và ghi lịch sử; admin không trực tiếp hoàn tất đơn giao tận nơi nữa. Toàn bộ trang giao hàng vẫn do Thành viên 3 viết, không tách sang chương khác.
- **3.5. Theo dõi và nhận hàng:** lịch sử đơn, thông tin vận đơn và điều kiện khách xác nhận nhận hàng.
- **3.6. Hóa đơn và doanh thu:** hoàn tất, phát hành hóa đơn một lần, tra cứu và số liệu doanh thu online sau hoàn; nêu rõ doanh thu khác lợi nhuận và không cộng lẫn khoản thu trả góp. Chỉ đánh dấu đây là thời điểm kích hoạt bảo hành/cộng điểm; chính sách chi tiết thuộc Chương 5/Chương 4.
- **3.7. Chính sách mua hàng, giao nhận và hủy đơn:** chỉ mô tả điều kiện đã có hoặc đánh dấu rõ chính sách đề xuất.
- **3.8. Đánh giá quy trình:** lợi ích vận hành, các trường hợp lỗi, hạn chế tích hợp và hướng cải thiện.

### 4.2. Tài liệu và minh chứng tự chuẩn bị

- Sơ đồ trạng thái và một kịch bản đặt hàng → admin xác nhận → shipper nhận giao → shipper giao/thu COD → hoàn tất.
- Ảnh Mua ngay khi giỏ đang có sản phẩm khác, checkout có bộ chọn địa chỉ, trang thanh toán, đơn khách, đơn quản trị, vận đơn, hóa đơn và doanh thu.
- Bảng đối chiếu tổng tiền, khoản thu và hóa đơn trên dữ liệu tự tạo.
- Kiểm tra Mua ngay giữ nguyên giỏ, đơn thành công, thiếu tồn, hủy/nhả tồn, chuyển trạng thái không hợp lệ, xuất hóa đơn một lần và điều kiện xác nhận nhận hàng. Kiểm tra đổi tỉnh xóa phường/xã cũ và địa chỉ thiếu/sai quan hệ bị từ chối.
- Khi chưa có cấu hình Sandbox, tự thực hiện COD hoặc mô phỏng và ghi rõ phần chưa kiểm chứng; không chờ thành viên khác cấu hình để viết phần còn lại.

**Mã nguồn cần đọc:** [orders](src/main/java/com/dienmay/orders), [CartController](src/main/java/com/dienmay/storefront/web/CartController.java), [bộ kiểm tra địa chỉ](src/main/java/com/dienmay/common/address), [StaffOrderRules](src/main/java/com/dienmay/orders/service/StaffOrderRules.java), [OnlineSalesSummary](src/main/java/com/dienmay/orders/service/OnlineSalesSummary.java), [InvoiceController](src/main/java/com/dienmay/sales/web/InvoiceController.java) và [giao diện đơn quản trị](src/main/resources/templates/orders/staff).

**Thuyết trình:** dùng giỏ/đơn tự chuẩn bị, trình diễn checkout, thanh toán, giao nhận và hóa đơn.

**Ranh giới nội dung:** chỉ ghi giá trị giảm được áp dụng và tổng tiền tại checkout. Quy tắc cấu hình voucher/chiến dịch và toàn bộ quy trình điểm/đổi/giao quà thuộc Chương 4. Chỉ nêu ảnh hưởng tổng hợp của khoản hoàn đến doanh thu; thao tác trả hàng và thanh toán kỳ trả góp thuộc Chương 5.

## 5. Thành viên 4: Chương 4 - Marketing, tích điểm và đổi quà thành viên

**Phụ trách duy nhất:** Thành viên 4.

### 5.1. Bố cục chương cần viết

- **4.1. Khách hàng mục tiêu và định vị:** nhu cầu mua điện máy, so sánh ngắn với đối thủ phù hợp và SWOT. Viết gọn phần thị trường để dành dung lượng cho chương trình thành viên; dữ liệu bên ngoài phải có nguồn và thời điểm.
- **4.2. Ưu đãi và voucher:** cấu hình, thời gian, điều kiện áp dụng, giá ưu đãi, giới hạn và kết quả hiển thị. Tự tạo giỏ/checkout để minh họa áp mã.
- **4.3. Banner và nội dung tiếp thị:** banner trang chủ, tin tức mẫu và liên kết đến sản phẩm/ưu đãi; không mô tả tin tức như một CMS đầy đủ.
- **4.4. Chính sách tích điểm:** 1.000đ sau giảm giá = 1 điểm, làm tròn xuống theo tổng đơn; chỉ cộng khi đơn online hoàn tất, cộng một lần theo hóa đơn. Đơn hủy/chưa hoàn tất không được cộng; thu kỳ trả góp không cộng thêm riêng.
- **4.5. Thu hồi điểm khi trả hàng:** tính lại trên tiền mua còn lại sau hoàn; nếu đã tiêu điểm thì có thể âm, điểm kiếm được sau bù số thiếu. Đây là nơi duy nhất giải thích chi tiết chính sách này, kèm ví dụ mua 10 triệu → 10.000 điểm, hoàn 2 triệu → thu hồi 2.000 điểm.
- **4.6. Danh mục và xác nhận đổi quà:** 13 quà gia dụng bếp có ảnh; ví dụ 10.000 điểm đổi bình siêu tốc. Kiểm tra đủ điểm/còn quà, trừ điểm và tồn quà, lưu lịch sử, chống gửi lặp. Tồn quà quản lý riêng; điểm không đổi thành tiền mặt.
- **4.7. Toàn bộ quy trình nhận/giao quà:** nhận tại cửa hàng hoặc giao tận nơi miễn phí; nhập người nhận và địa chỉ tỉnh/thành → phường/xã → địa chỉ cụ thể. Luồng giao tận nơi: Chờ giao → Đang giao → Đã nhận, có đơn vị vận chuyển/mã vận đơn và xác nhận nhận của khách. Nhận tại cửa hàng do quản trị xác nhận; hủy và hoàn điểm/tồn quà chỉ trước khi bàn giao. Sửa hồ sơ không đổi địa chỉ của lượt đổi đã tạo.
- **4.8. Đánh giá và kế hoạch duy trì khách:** lợi ích, hạn chế, rủi ro lạm dụng và một kế hoạch tiếp thị ngắn với ngân sách/chỉ số giả định được ghi rõ.

### 5.2. Tài liệu và minh chứng tự chuẩn bị

- Bảng so sánh ngắn, SWOT và một kế hoạch tiếp thị có giả định rõ ràng.
- Ảnh ưu đãi/voucher, trang điểm thưởng, lịch sử điểm, danh mục quà, xác nhận địa chỉ, quản trị giao quà và mã vận đơn.
- Sơ đồ tích điểm → đổi quà → nhận quà/hủy hoàn điểm; bảng tách trường hợp trả hàng thu hồi điểm với trường hợp hủy quà hoàn điểm.
- Kiểm tra voucher hợp lệ/không đủ điều kiện; đơn chưa hoàn tất chưa cộng điểm; hoàn tất cộng đúng một lần; đủ/thiếu điểm, hết quà, gửi lại biểu mẫu, hủy trước giao, chặn hủy sau bàn giao, nhận quà tại cửa hàng không bắt nhập địa chỉ và thu hồi điểm khi trả hàng.
- Tự đặt/hoàn tất hoặc trả một đơn thử khi cần minh chứng điểm. Các thao tác đó chỉ là chuẩn bị dữ liệu; không viết lại toàn bộ Chương 3 hoặc Chương 5. Điểm được cấp để thử nghiệm phải ghi là dữ liệu demo, không ghi thành điểm khách kiếm từ mua hàng.

**Mã nguồn cần đọc:** [marketing](src/main/java/com/dienmay/marketing), [loyalty](src/main/java/com/dienmay/loyalty), [hướng dẫn điểm/quà](docs/loyalty.md), [giao diện điểm/quà](src/main/resources/templates/loyalty), [schema điểm](src/main/resources/db/migration/V2__loyalty_rewards.sql), [schema giao quà](src/main/resources/db/migration/V3__reward_photos_and_delivery.sql), [MarketingBlogService](src/main/java/com/dienmay/storefront/service/MarketingBlogService.java) và [giao diện marketing](src/main/resources/templates/marketing).

**Thuyết trình:** khách hàng mục tiêu, ưu đãi và demo trọn một lượt đổi quà có giao nhận; giải thích trường hợp trả hàng làm giảm điểm.

**Ranh giới nội dung:** viết trọn chính sách và chức năng điểm/quà, gồm cả giao quà và thu hồi điểm. Giao hàng bán thuộc Chương 3; phiếu trả hàng, hoàn tiền, bảo hành và trả góp thuộc Chương 5. Không chia phần khách đổi quà và phần quản trị giao quà cho hai người. Chỉ đề xuất chiến dịch, không thực hiện quảng cáo thật.

## 6. Thành viên 5: Chương 5 - Trả góp, hậu mãi và chăm sóc khách hàng

**Phụ trách duy nhất:** Thành viên 5.

### 6.1. Bố cục chương cần viết

- **5.1. Nhu cầu tài chính và chăm sóc sau mua:** đặc thù hàng điện máy giá trị cao, lý do cần trả góp, bảo hành và chính sách trả hàng minh bạch.
- **5.2. Ước tính và đăng ký trả góp:** gói, trả trước, kỳ hạn, thông tin đăng ký và hồ sơ của khách.
- **5.3. Duyệt và quản lý hợp đồng:** duyệt/từ chối, lịch thu, trạng thái và quyền xem hồ sơ.
- **5.4. Trả trước và thu kỳ:** thanh toán qua chức năng hiện có, VNPAY Sandbox theo cấu hình, cập nhật dư nợ và tránh thu trùng. Mô tả theo luồng trả góp, không sao chép cơ chế thanh toán đơn.
- **5.5. Trả hàng và hoàn tiền nội bộ:** mặc định trả hàng trong 7 ngày, hủy toàn hóa đơn trong ngày khi đủ điều kiện; kiểm tra số lượng/số tiền còn được hoàn, cập nhật tồn và vô hiệu bảo hành của thiết bị đã trả. Không hoàn vượt tiền đã thu; thiết bị đang sửa bảo hành phải xử lý xong trước khi trả. Chỉ dẫn sang mục 4.5 về tác động đến điểm, không viết lại quy tắc điểm.
- **5.6. Bảo hành điện tử:** serial, thời hạn, tra cứu công khai và theo tài khoản.
- **5.7. Phiếu sửa chữa:** tiếp nhận, xử lý, theo dõi, trả máy và các điều kiện chuyển trạng thái.
- **5.8. Đánh giá chất lượng hậu mãi:** lợi ích cho khách, hạn chế thực tế và giải pháp phát triển.

### 6.2. Tài liệu và minh chứng tự chuẩn bị

- Ảnh đăng ký/duyệt trả góp, hợp đồng, lịch thu và thanh toán theo điều kiện chạy được.
- Ảnh hóa đơn liên quan, phiếu trả, tra bảo hành và phiếu sửa.
- Sơ đồ trả góp; sơ đồ trả hàng/bảo hành; bảng điều kiện chấp nhận/từ chối.
- Kiểm tra khách chỉ xem hồ sơ của mình, duyệt hồ sơ, thu kỳ không trùng, trả ngoài điều kiện, khoản hoàn không vượt giới hạn, serial không tồn tại và chuyển trạng thái sửa không hợp lệ.
- Tự chuẩn bị đơn hoàn tất/hóa đơn/serial thử nghiệm bằng giao diện hoặc fixture sẵn có; không yêu cầu chờ Thành viên 2 nhập hàng hay Thành viên 3 tạo đơn. Các bước chuẩn bị dữ liệu không cần viết lại thành nội dung của Chương 5.

**Mã nguồn cần đọc:** [ReturnService](src/main/java/com/dienmay/sales/service/ReturnService.java), [InstallmentController](src/main/java/com/dienmay/sales/web/InstallmentController.java), [InstallmentService](src/main/java/com/dienmay/sales/service/InstallmentService.java), [warranty](src/main/java/com/dienmay/warranty), [trả góp khách](src/main/resources/templates/storefront/installments) và [trả hàng](src/main/resources/templates/pos/returns).

**Thuyết trình:** dùng dữ liệu đã tự chuẩn bị để minh họa một hồ sơ trả góp và một quy trình hậu mãi.

**Ranh giới nội dung:** không trình bày lại checkout, giao hàng hoặc báo cáo doanh thu. Phần này chỉ xử lý hồ sơ trả góp, hàng đã bán và dịch vụ sau mua. Toàn bộ tích điểm, đổi quà, giao quà và chính sách thu hồi điểm thuộc Chương 4.

## 7. Cách làm độc lập, hạn chế chờ nhau

1. **Mỗi người một file chương.** Đặt tên `Chuong_1.md` đến `Chuong_5.md`; ảnh nằm trong thư mục riêng tương ứng. Mỗi người tự viết, tự sửa và tự hoàn thiện chương của mình.
2. **Dùng cùng phiên bản project và cùng tên đề tài.** Đây là thông tin chốt chung lúc bắt đầu, không phải nội dung phải viết chung.
3. **Ưu tiên chạy demo trên máy riêng.** Khi dùng chung một máy, mỗi người tự tạo bộ dữ liệu riêng và ghi mã sản phẩm/đơn/hồ sơ của mình; không dùng một đơn hàng đang được người khác thao tác.
4. **Tự chuẩn bị điều kiện đầu vào.** Cần giỏ thì tự thêm sản phẩm mẫu; cần đơn thì tự đặt; cần hóa đơn thì tự hoàn tất một đơn thử. Các thao tác này chỉ để tạo minh chứng cho chương của mình.
5. **Không chờ ảnh, bản thảo hoặc số liệu của người khác.** Mỗi chương dùng nguồn, ảnh và dữ liệu mà người phụ trách tự kiểm chứng. Có thể nhắc tên chức năng ở chương khác nhưng không sao chép phần giải thích chi tiết.
6. **Ghép ở cuối.** Người phụ trách nộp chương hoàn chỉnh cùng ảnh, bảng kiểm, nguồn và slide. Thành viên 1 ghép theo đúng thứ tự; mỗi tác giả tự sửa chương của mình khi phát hiện sai sót.

Các chức năng có liên quan trong phần mềm vẫn có thể được nghiên cứu và viết báo cáo độc lập. Việc tự tạo dữ liệu thử giúp giảm phụ thuộc về tiến độ, không thay đổi quan hệ nghiệp vụ của hệ thống.

## 8. Yêu cầu đầu ra thống nhất

Mỗi người nộp trọn bộ cho chương mình:

- Nội dung theo bố cục đã giao, có mở đầu ngắn và đánh giá cuối chương.
- Ảnh tự chụp có chú thích, đúng phiên bản đang mô tả; tên ảnh có tiền tố chương để không trùng.
- Bảng kiểm thử gồm đầu vào, bước thực hiện, kết quả mong đợi, kết quả thực tế và trạng thái; chưa chạy thì ghi “chưa kiểm tra”.
- Danh sách hạn chế/lỗi còn tồn tại và nguồn tham khảo của chương.
- Slide, kịch bản demo riêng và ít nhất ba câu hỏi bảo vệ kèm ý trả lời.

Không ấn định cùng số trang cho mọi người. Độ dài theo nội dung, ảnh và minh chứng; tỷ lệ công việc xem xét cả nghiên cứu code, chuẩn bị dữ liệu, kiểm thử, viết bài và thuyết trình.

**Thông tin cần mô tả đúng:**

- Code hiện tại có khách `CUSTOMER`, quản trị `ADMIN`, nhân viên giao hàng `SHIPPER` và các trang công khai; không bê các vai trò hoặc màn hình quản trị cũ chưa được bật vào kết quả hiện tại.
- Trả góp đã có đăng ký và hồ sơ theo tài khoản khách, trả trước/thu kỳ qua VNPAY theo cấu hình; cần kiểm chứng các bước thực tế.
- Phân biệt thanh toán COD, mô phỏng và Sandbox; khoản hoàn nội bộ không đồng nghĩa tự chuyển tiền qua ngân hàng.
- Đơn mua hàng có trang shipper riêng để nhận giao và hoàn tất, admin xác nhận và theo dõi. Mã vận đơn nội bộ được tạo khi nhận giao; chưa có GPS, phân tuyến tự động hoặc đối soát tiền COD. Giao quà vẫn do admin xử lý theo Chương 4.
- Tin tức hiện dùng nội dung mẫu trong `MarketingBlogService`; không mô tả như CMS đầy đủ.
- Chương trình điểm hiện có là 1.000đ sau giảm giá = 1 điểm và đổi quà gia dụng; không gọi thành ví tiền hoặc khẳng định đổi điểm thành tiền mặt. Quà giao tận nơi miễn phí theo chức năng hiện tại, không suy ra mọi đơn mua hàng đều được miễn phí vận chuyển.
- Chọn địa chỉ đang dùng danh mục hai cấp tỉnh/thành → phường/xã, không thêm bước quận/huyện vào mô tả giao diện mới. Dữ liệu lưu tại project, không phải gọi API nhà nước theo thời gian thực.
- Chatbot, chat realtime, social login hoặc tính năng khác của mẫu chỉ được đưa vào kết quả khi project thực sự có code và minh chứng.
- Số liệu tài chính giả định, số liệu thị trường và kết quả demo phải được ghi rõ nguồn gốc. Có file test không có nghĩa toàn bộ test đã chạy thành công.

## 9. Bảng ngắn để đưa vào báo cáo

| MSSV | Họ và tên | Phần báo cáo phụ trách độc lập | Nội dung công việc | Tỷ lệ dự kiến |
|---|---|---|---|---|
| Điền MSSV | Thành viên 1 | Chương 1 | Tổng quan, mô hình B2C, kiến trúc, tài khoản, phân quyền và môi trường chạy; tự làm hình, kiểm chứng, slide của chương; chuẩn bị phần đầu/cuối và ghép định dạng báo cáo. | 20% |
| Điền MSSV | Thành viên 2 | Chương 2 | Danh mục, sản phẩm, nhà cung cấp, nhập kho, serial, tìm kiếm, so sánh và giỏ hàng; tự viết, chuẩn bị dữ liệu, kiểm thử, hình minh họa và slide. | 20% |
| Điền MSSV | Thành viên 3 | Chương 3 | Mua ngay độc lập với giỏ, địa chỉ giao hàng, đặt hàng, giữ tồn, thanh toán, giao nhận, hóa đơn và doanh thu; tự viết, kiểm thử, chuẩn bị minh chứng và slide. | 20% |
| Điền MSSV | Thành viên 4 | Chương 4 | Marketing, ưu đãi/voucher, toàn bộ tích điểm–thu hồi điểm–đổi quà–giao quà, kế hoạch giữ khách; tự viết, chuẩn bị dữ liệu, kiểm chứng và làm slide. | 20% |
| Điền MSSV | Thành viên 5 | Chương 5 | Trả góp, lịch thu, trả hàng, khoản hoàn nội bộ, bảo hành và chăm sóc sau mua; tự chuẩn bị dữ liệu, viết, kiểm thử, chụp hình và làm slide. | 20% |

## 10. Nguồn tham khảo để bắt đầu

- Báo cáo mẫu: `C:\Users\TIN\Downloads\BaoCaoTMDT1.pdf`, dùng để tham khảo cách trình bày.
- [Báo cáo hiện có](BAO_CAO_DO_AN_THE_GIOI_DIEN_MAY.md): tài liệu nền; bố cục trong bản phân công này được sắp lại để mỗi người viết một phần riêng. Báo cáo hiện có chưa được chỉnh sửa theo bố cục mới.
- [Use case](docs/use-cases.md), [kiến trúc](docs/kien-truc.md), [hướng dẫn demo](docs/demo.md) và [kiểm thử tham khảo](docs/testing.md): dùng để đọc nghiệp vụ và chuẩn bị chạy; đối chiếu code vì có mô tả chưa cập nhật.
- [Mua ngay, điểm và quà](docs/loyalty.md), [địa chỉ Việt Nam](docs/vietnam-addresses.md) và [nguồn ảnh quà](docs/reward-image-sources.md): nội dung bổ sung của bản website mới.
- [Nhân viên giao hàng](docs/delivery.md): quy trình mới thuộc toàn bộ Chương 3.
- [pom.xml](pom.xml), [mã kiểm thử](src/test) và các đường dẫn module tại từng chương: phục vụ việc nghiên cứu và tự kiểm chứng.

## 11. Mốc bàn giao đề xuất

Không ấn định ngày khi chưa có hạn nộp của lớp. Các mốc tính tương đối từ ngày nhóm bắt đầu:

| Mốc | Việc mỗi người tự hoàn thành |
|---|---|
| Ngày 1 | Chạy project, nhận chương, đọc code/tài liệu liên quan và chốt đề cương chương của mình. |
| Ngày 2–3 | Viết bản thảo, tự tạo dữ liệu và chụp ảnh; thực hiện song song cả 5 chương. |
| Ngày 4 | Hoàn thiện quy trình/chính sách, bảng kiểm thử và nguồn; nộp chương cùng ảnh và slide. |
| Ngày 5 | Thành viên 1 ghép định dạng; từng tác giả kiểm tra và sửa chính chương mình. |
| Ngày 6 | Diễn tập: mỗi người trình bày chương mình và dùng bộ dữ liệu demo đã tự chuẩn bị. |

**Tiêu chí hoàn thành:** có đủ nội dung, ảnh có chú thích, sơ đồ hoặc bảng quy trình, kiểm thử thực tế ghi trung thực, hạn chế và nguồn tham khảo. Một chương chưa có minh chứng không tính là đã hoàn thành chỉ vì đã đủ số trang.
