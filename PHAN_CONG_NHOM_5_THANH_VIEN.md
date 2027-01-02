# PHÂN CÔNG BÁO CÁO CHO NHÓM 5 THÀNH VIÊN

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
| Thành viên 3 | **Chương 3. Đặt hàng, thanh toán và giao nhận** | Checkout, đơn hàng, thanh toán đơn, vận chuyển, hóa đơn và doanh thu | 20% |
| Thành viên 4 | **Chương 4. Phân tích thị trường và chiến lược marketing** | Thị trường, đối thủ, SWOT, tiếp thị, ưu đãi, voucher, banner và tin tức | 20% |
| Thành viên 5 | **Chương 5. Trả góp, hậu mãi và chăm sóc khách hàng** | Hồ sơ trả góp, lịch thu, trả hàng, khoản hoàn nội bộ, bảo hành và phiếu sửa | 20% |
| **Tổng** | **5 chương / 5 người** | | **100%** |

**Một người viết toàn bộ chương của mình.** Không có mục “người này viết bản đầu, người kia bổ sung” hoặc yêu cầu nhận nội dung từ thành viên khác mới được bắt đầu.

Mỗi chương kết thúc bằng nhận xét về lợi ích, hạn chế và hướng cải thiện của chính phần đó. Phần kết luận chung nằm cuối báo cáo, ngoài 5 chương; Thành viên 1 viết ngắn dựa trên phạm vi project. Thành viên 1 cũng làm bìa, lời cảm ơn, bảng phân công, mục lục và ghép định dạng bản cuối. Từng người tự hoàn thiện nội dung và nguồn tham khảo trước khi nộp, người ghép chỉ thực hiện việc ghép và chuẩn hóa trình bày.

## 2. Thành viên 1: Chương 1 - Tổng quan đề tài, kiến trúc và tài khoản

**Phụ trách duy nhất:** Thành viên 1.

### 2.1. Bố cục chương cần viết

- **1.1. Lý do chọn đề tài:** nhu cầu mua điện máy trực tuyến, các khó khăn khi xem thông số, mua hàng giá trị cao và theo dõi dịch vụ.
- **1.2. Mục tiêu, đối tượng và phạm vi:** cửa hàng B2C, khách hàng, quản trị viên; giới thiệu ngắn các nhóm chức năng của website.
- **1.3. Công nghệ và kiến trúc:** Java 21, Spring Boot MVC, Thymeleaf, Spring Security, JPA, MySQL, Flyway và Docker Compose; luồng trình duyệt → controller → service → repository → database.
- **1.4. Tổ chức mã nguồn và dữ liệu tổng thể:** nhóm module, quan hệ tổng quan giữa tài khoản, sản phẩm, đơn hàng và các hồ sơ nghiệp vụ. Chỉ trình bày tổng thể, không mô tả chi tiết từng quy trình ở chương khác.
- **1.5. Tài khoản và bảo mật truy cập:** đăng ký, đăng nhập khách, hồ sơ, đổi/quên mật khẩu, đăng nhập quản trị, phân quyền và quyền sở hữu dữ liệu.
- **1.6. Môi trường chạy và dữ liệu thử nghiệm:** cách khởi động bản demo, cổng truy cập, dữ liệu mẫu, giới hạn SMTP và các cấu hình bên ngoài.
- **1.7. Đánh giá phần nền tảng:** điểm đạt được, hạn chế và hướng cải thiện.

### 2.2. Tài liệu và minh chứng tự chuẩn bị

- Một sơ đồ kiến trúc, một sơ đồ dữ liệu tổng quan và bảng phân quyền.
- Ảnh đăng ký, đăng nhập khách, hồ sơ và đăng nhập quản trị.
- Hướng dẫn chạy demo và kết quả kiểm tra truy cập các nhóm trang.
- Kiểm tra đăng ký hợp lệ/không hợp lệ, sai mật khẩu, khách vào trang quản trị, trang yêu cầu đăng nhập và quyền xem dữ liệu riêng. Quên mật khẩu cần SMTP; ghi rõ nếu chưa kiểm chứng gửi email.

**Mã nguồn cần đọc:** [SecurityConfig](src/main/java/com/dienmay/config/SecurityConfig.java), [customer](src/main/java/com/dienmay/customer), [auth](src/main/java/com/dienmay/auth), [schema V1](src/main/resources/db/migration/V1__init_schema.sql), [Docker Compose](docker-compose.yml) và [Dockerfile](Dockerfile).

**Thuyết trình:** giới thiệu đề tài, mục tiêu, kiến trúc, tài khoản và phân quyền.

**Ranh giới nội dung:** chỉ giới thiệu tên các chức năng bán hàng, marketing và hậu mãi; toàn bộ mô tả giao diện và quy trình chi tiết của chúng thuộc các chương sau.

## 3. Thành viên 2: Chương 2 - Quản lý hàng hóa và trải nghiệm mua sắm

**Phụ trách duy nhất:** Thành viên 2.

### 3.1. Bố cục chương cần viết

- **2.1. Danh mục, thương hiệu và sản phẩm:** tạo/sửa thông tin, ảnh, thông số, giá và trạng thái bán.
- **2.2. Nguồn hàng và nhà cung cấp:** thông tin nhà cung cấp, vai trò của nguồn hàng trong vận hành cửa hàng.
- **2.3. Nhập hàng và serial:** phiếu nhập, chứng từ/chữ ký theo luồng hiện có, hoàn tất phiếu, ghi nhận serial và cập nhật tồn.
- **2.4. Quản lý tồn và khả năng bán:** phân biệt tồn thực tế, lượng giữ cho đơn và lượng có thể bán; minh họa cách tra tồn/lịch sử serial. Chỉ mô tả ý nghĩa số liệu, không viết lại cơ chế giữ/nhả hàng khi đặt đơn.
- **2.5. Khám phá sản phẩm:** điều hướng danh mục, danh sách, tìm kiếm, lọc, sắp xếp, chi tiết và thông số.
- **2.6. So sánh sản phẩm và giỏ hàng:** chọn sản phẩm, đối chiếu thông số, thêm/xóa/sửa số lượng giỏ.
- **2.7. Lợi ích, hạn chế và cải thiện:** thuận tiện khi chọn hàng, minh bạch thông tin và khả năng mở rộng quản lý hàng hóa.

### 3.2. Tài liệu và minh chứng tự chuẩn bị

- Ảnh quản trị sản phẩm, nhà cung cấp, phiếu nhập, tồn và serial.
- Ảnh danh sách, bộ lọc, chi tiết, so sánh và giỏ hàng.
- Một sơ đồ nhập hàng → có tồn → hiển thị sản phẩm → thêm giỏ.
- Kiểm tra lọc đúng, sản phẩm ngừng bán, số lượng giỏ không hợp lệ, tồn trước/sau hoàn tất phiếu nhập và serial trùng bị từ chối.

**Mã nguồn cần đọc:** [catalog](src/main/java/com/dienmay/catalog), [storefront](src/main/java/com/dienmay/storefront), [inventory](src/main/java/com/dienmay/inventory), [giao diện storefront](src/main/resources/templates/storefront) và [giao diện kho](src/main/resources/templates/inventory).

**Thuyết trình:** quản lý nguồn hàng, sản phẩm, tìm kiếm, so sánh và giỏ hàng.

**Ranh giới nội dung:** dừng ở giỏ hàng. Checkout, xử lý đơn, vận chuyển và hóa đơn thuộc Chương 3; cấu hình Flash Sale, voucher, banner và nội dung tin tức thuộc Chương 4.

## 4. Thành viên 3: Chương 3 - Đặt hàng, thanh toán và giao nhận

**Phụ trách duy nhất:** Thành viên 3.

### 4.1. Bố cục chương cần viết

- **3.1. Đặt hàng:** từ giỏ sang checkout, thông tin nhận hàng, kiểm tra dữ liệu, giá trị thanh toán và tạo đơn.
- **3.2. Giữ tồn và vòng đời đơn:** điều kiện đủ hàng, trạng thái, hủy, hết hạn và giải phóng lượng giữ.
- **3.3. Thanh toán đơn:** COD, mô phỏng demo và VNPAY Sandbox theo cấu hình; mô tả kết quả thành công/thất bại/chờ xác nhận và tránh ghi nhận lặp.
- **3.4. Xử lý đơn quản trị:** xác nhận, chuẩn bị, nhập đơn vị vận chuyển, mã vận đơn và cập nhật trạng thái.
- **3.5. Theo dõi và nhận hàng:** lịch sử đơn, thông tin vận đơn và điều kiện khách xác nhận nhận hàng.
- **3.6. Hóa đơn và doanh thu:** hoàn tất, phát hành hóa đơn, tra cứu và số liệu doanh thu online sau hoàn; nêu rõ doanh thu khác lợi nhuận và không cộng lẫn khoản thu trả góp.
- **3.7. Chính sách mua hàng, giao nhận và hủy đơn:** chỉ mô tả điều kiện đã có hoặc đánh dấu rõ chính sách đề xuất.
- **3.8. Đánh giá quy trình:** lợi ích vận hành, các trường hợp lỗi, hạn chế tích hợp và hướng cải thiện.

### 4.2. Tài liệu và minh chứng tự chuẩn bị

- Sơ đồ trạng thái và một kịch bản đặt hàng đến hoàn tất.
- Ảnh checkout, trang thanh toán, đơn khách, đơn quản trị, vận đơn, hóa đơn và doanh thu.
- Bảng đối chiếu tổng tiền, khoản thu và hóa đơn trên dữ liệu tự tạo.
- Kiểm tra đơn thành công, thiếu tồn, hủy/nhả tồn, chuyển trạng thái không hợp lệ, xuất hóa đơn một lần và điều kiện xác nhận nhận hàng.
- Khi chưa có cấu hình Sandbox, tự thực hiện COD hoặc mô phỏng và ghi rõ phần chưa kiểm chứng; không chờ thành viên khác cấu hình để viết phần còn lại.

**Mã nguồn cần đọc:** [orders](src/main/java/com/dienmay/orders), [StaffOrderRules](src/main/java/com/dienmay/orders/service/StaffOrderRules.java), [OnlineSalesSummary](src/main/java/com/dienmay/orders/service/OnlineSalesSummary.java), [InvoiceController](src/main/java/com/dienmay/sales/web/InvoiceController.java) và [giao diện đơn quản trị](src/main/resources/templates/orders/staff).

**Thuyết trình:** dùng giỏ/đơn tự chuẩn bị, trình diễn checkout, thanh toán, giao nhận và hóa đơn.

**Ranh giới nội dung:** chỉ ghi giá trị giảm được áp dụng và tổng tiền tại checkout. Quy tắc cấu hình voucher/chiến dịch thuộc Chương 4. Chỉ nêu ảnh hưởng tổng hợp của khoản hoàn đến doanh thu; thao tác trả hàng và thanh toán kỳ trả góp thuộc Chương 5.

## 5. Thành viên 4: Chương 4 - Phân tích thị trường và chiến lược marketing

**Phụ trách duy nhất:** Thành viên 4.

### 5.1. Bố cục chương cần viết

- **4.1. Thị trường và khách hàng mục tiêu:** bối cảnh ngành điện máy, phân khúc và nhu cầu mua online; số liệu có nguồn và năm công bố.
- **4.2. Đối thủ cạnh tranh:** chọn đối thủ phù hợp, so sánh theo sản phẩm, giá, giao nhận, hậu mãi và trải nghiệm online; chỉ kết luận các điểm có nguồn.
- **4.3. SWOT và định vị:** điểm mạnh, hạn chế, cơ hội, thách thức và định hướng cạnh tranh phù hợp với cửa hàng.
- **4.4. Ưu đãi và Flash Sale:** cấu hình, duyệt/ngừng, thời gian, sản phẩm tham gia, giá và cách hiển thị.
- **4.5. Voucher:** điều kiện áp dụng, hiệu lực, quy trình quản trị và cách khách sử dụng. Tự tạo một giỏ/checkout minh họa nếu cần ảnh áp mã.
- **4.6. Banner, tin tức và Content Marketing:** bố trí nội dung, liên kết về sản phẩm/ưu đãi và cơ chế nội dung mẫu hiện có.
- **4.7. Kế hoạch tiếp thị và tài chính sơ bộ:** chiến dịch đề xuất, kênh, ngân sách, chỉ số dự kiến; bảng giả định chi phí/doanh thu/lợi nhuận. Phân biệt giả định với kết quả kinh doanh thực tế.
- **4.8. Đánh giá và hướng phát triển:** hiệu quả kỳ vọng, giới hạn của các công cụ hiện có và đề xuất cải thiện.

### 5.2. Tài liệu và minh chứng tự chuẩn bị

- Bảng so sánh đối thủ và SWOT có căn cứ.
- Ảnh cấu hình/hiển thị Flash Sale, voucher, banner và tin tức.
- Một chiến dịch đề xuất gồm mục tiêu, khách hàng, thông điệp, kênh, ngân sách giả định và chỉ số dự kiến.
- Kiểm tra voucher hợp lệ/không tồn tại/hết hạn, đơn chưa đủ điều kiện, chương trình chưa bắt đầu/đã hết, banner đổi trạng thái và liên kết bài viết.

**Mã nguồn cần đọc:** [marketing](src/main/java/com/dienmay/marketing), [MarketingBlogService](src/main/java/com/dienmay/storefront/service/MarketingBlogService.java), [giao diện marketing](src/main/resources/templates/marketing), [tin tức](src/main/resources/templates/storefront/blog) và [trang chủ](src/main/resources/templates/storefront/home.html).

**Thuyết trình:** khách hàng mục tiêu, định vị, chiến dịch và một minh họa ưu đãi/voucher đang hoạt động.

**Ranh giới nội dung:** phụ trách thu hút khách và công cụ tiếp thị. Quy trình bán/giao hàng thuộc Chương 3; chăm sóc sau mua, trả hàng, bảo hành và trả góp thuộc Chương 5. Chỉ đề xuất chiến dịch, không phải thực hiện quảng cáo thật.

## 6. Thành viên 5: Chương 5 - Trả góp, hậu mãi và chăm sóc khách hàng

**Phụ trách duy nhất:** Thành viên 5.

### 6.1. Bố cục chương cần viết

- **5.1. Nhu cầu tài chính và chăm sóc sau mua:** đặc thù hàng điện máy giá trị cao, lý do cần trả góp, bảo hành và chính sách trả hàng minh bạch.
- **5.2. Ước tính và đăng ký trả góp:** gói, trả trước, kỳ hạn, thông tin đăng ký và hồ sơ của khách.
- **5.3. Duyệt và quản lý hợp đồng:** duyệt/từ chối, lịch thu, trạng thái và quyền xem hồ sơ.
- **5.4. Trả trước và thu kỳ:** thanh toán qua chức năng hiện có, VNPAY Sandbox theo cấu hình, cập nhật dư nợ và tránh thu trùng. Mô tả theo luồng trả góp, không sao chép cơ chế thanh toán đơn.
- **5.5. Trả hàng và hoàn tiền nội bộ:** điều kiện, phiếu trả, số lượng/số tiền còn được hoàn, thay đổi tồn và ảnh hưởng đến bảo hành.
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

**Ranh giới nội dung:** không trình bày lại checkout, giao hàng hoặc báo cáo doanh thu. Phần này chỉ xử lý hồ sơ trả góp, hàng đã bán và dịch vụ sau mua.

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

- Code hiện tại có khu vực khách `CUSTOMER`, khu vực nội bộ dành cho `ADMIN` và các trang công khai; không bê mô tả nhiều vai trò từ tài liệu cũ.
- Trả góp đã có đăng ký và hồ sơ theo tài khoản khách, trả trước/thu kỳ qua VNPAY theo cấu hình; cần kiểm chứng các bước thực tế.
- Phân biệt thanh toán COD, mô phỏng và Sandbox; khoản hoàn nội bộ không đồng nghĩa tự chuyển tiền qua ngân hàng.
- Vận chuyển được cập nhật thủ công bằng trạng thái, đơn vị vận chuyển và mã vận đơn; không khẳng định có GPS hoặc quản lý đội shipper.
- Tin tức hiện dùng nội dung mẫu trong `MarketingBlogService`; không mô tả như CMS đầy đủ.
- One Xu, chatbot, chat realtime, social login hoặc tính năng khác của mẫu chỉ được đưa vào kết quả khi project thực sự có code và minh chứng.
- Số liệu tài chính giả định, số liệu thị trường và kết quả demo phải được ghi rõ nguồn gốc. Có file test không có nghĩa toàn bộ test đã chạy thành công.

## 9. Bảng ngắn để đưa vào báo cáo

| MSSV | Họ và tên | Phần báo cáo phụ trách độc lập | Nội dung công việc | Tỷ lệ dự kiến |
|---|---|---|---|---|
| Điền MSSV | Thành viên 1 | Chương 1 | Tổng quan, mô hình B2C, kiến trúc, tài khoản, phân quyền và môi trường chạy; tự làm hình, kiểm chứng, slide của chương; chuẩn bị phần đầu/cuối và ghép định dạng báo cáo. | 20% |
| Điền MSSV | Thành viên 2 | Chương 2 | Danh mục, sản phẩm, nhà cung cấp, nhập kho, serial, tìm kiếm, so sánh và giỏ hàng; tự viết, chuẩn bị dữ liệu, kiểm thử, hình minh họa và slide. | 20% |
| Điền MSSV | Thành viên 3 | Chương 3 | Đặt hàng, giữ tồn, thanh toán đơn, giao nhận, hóa đơn, doanh thu và chính sách mua/hủy đơn; tự viết, kiểm thử, chuẩn bị minh chứng và slide. | 20% |
| Điền MSSV | Thành viên 4 | Chương 4 | Thị trường, đối thủ, SWOT, định vị, ưu đãi, voucher, banner, tin tức, kế hoạch tiếp thị và tài chính giả định; tự viết, kiểm chứng và làm slide. | 20% |
| Điền MSSV | Thành viên 5 | Chương 5 | Trả góp, lịch thu, trả hàng, khoản hoàn nội bộ, bảo hành và chăm sóc sau mua; tự chuẩn bị dữ liệu, viết, kiểm thử, chụp hình và làm slide. | 20% |

## 10. Nguồn tham khảo để bắt đầu

- Báo cáo mẫu: `C:\Users\TIN\Downloads\BaoCaoTMDT1.pdf`, dùng để tham khảo cách trình bày.
- [Báo cáo hiện có](BAO_CAO_DO_AN_THE_GIOI_DIEN_MAY.md): tài liệu nền; bố cục trong bản phân công này được sắp lại để mỗi người viết một phần riêng. Báo cáo hiện có chưa được chỉnh sửa theo bố cục mới.
- [Use case](docs/use-cases.md), [kiến trúc](docs/kien-truc.md), [hướng dẫn demo](docs/demo.md) và [kiểm thử tham khảo](docs/testing.md): dùng để đọc nghiệp vụ và chuẩn bị chạy; đối chiếu code vì có mô tả chưa cập nhật.
- [pom.xml](pom.xml), [mã kiểm thử](src/test) và các đường dẫn module tại từng chương: phục vụ việc nghiên cứu và tự kiểm chứng.
