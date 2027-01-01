package com.dienmay.storefront.service;

import com.dienmay.storefront.dto.BlogPostView;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Cung cấp các bài viết tin tức khuyến mãi, chương trình Flash Sale và cẩm nang mua sắm
 * hiển thị ở trang chủ và chuyên trang /tin-tuc.
 */
@Service
public class MarketingBlogService {
    private static final List<BlogPostView> POSTS = List.of(
            new BlogPostView(
                    "sieu-sale-giam-50-do-gia-dung-online",
                    "GIẢM SỐC 50% GIA DỤNG",
                    "Đại tiệc Đồ Gia Dụng giảm chạm sàn đến 50% — Chỉ bán online mỗi ngày",
                    "Hàng loạt bếp điện từ, máy hút bụi không dây và phụ kiện gia đình chính hãng đồng loạt giảm 45% – 52%, giao nhanh tận nơi kèm bảo hành điện tử Serial.",
                    "01/01/2027",
                    "3 phút đọc",
                    "/images/banners/hero-festive-sale.jpg",
                    List.of(
                            "Giảm trực tiếp 45% – 52% cho các mẫu Bếp điện, Máy hút bụi và Phụ kiện chọn lọc.",
                            "Mỗi mẫu có số suất ưu đãi giới hạn mỗi đợt — hiển thị trực tiếp thanh suất còn lại trên thẻ sản phẩm.",
                            "Nhập thêm mã GIADUNG50 tại bước thanh toán để giảm thêm 10% (tối đa 300.000đ) cho đơn từ 1 triệu."
                    ),
                    List.of(
                            "Nhằm tri ân khách hàng mua sắm trực tuyến, Thế Giới Điện Máy triển khai chương trình Siêu Sale Đồ Gia Dụng với mức giảm sâu đến 50% trên giá niêm yết. Tất cả sản phẩm tham gia đều là hàng chính hãng mới 100%, nguyên seal và được kích hoạt bảo hành điện tử tự động theo mã Serial ngay khi bàn giao.",
                            "Điểm nổi bật của đợt ưu đãi lần này là mức giá chạm sàn dành riêng cho khách đặt hàng online: từ bếp điện từ đôi tiết kiệm điện, máy hút bụi cầm tay lực hút mạnh cho đến bộ phụ kiện tiện ích gia đình. Số lượng suất khuyến mãi được cập nhật theo thời gian thực để khách hàng dễ dàng theo dõi và giữ suất nhanh chóng.",
                            "Ngoài mức giảm trực tiếp trên từng sản phẩm, khách hàng có thể cộng dồn mã giảm giá GIADUNG50 tại bước đặt hàng và thanh toán linh hoạt bằng tiền mặt COD hoặc chuyển khoản qua cổng VNPAY bảo mật."
                    ),
                    "GIADUNG50",
                    "Giảm thêm 10% (tối đa 300.000đ) cho đơn hàng từ 1.000.000đ",
                    "Săn deal Đồ Gia Dụng -50%",
                    "/#khuyen-mai-online",
                    true
            ),
            new BlogPostView(
                    "dai-tiec-flash-sale-tivi-dien-lanh-online",
                    "FLASH SALE ĐIỆN LẠNH",
                    "Flash Sale Tivi 4K, Tủ lạnh Inverter, Máy giặt & Điều hòa — Giảm sâu đến 31%",
                    "Cơ hội nâng cấp trọn bộ thiết bị điện tử điện lạnh cho gia đình với giá ưu đãi giới hạn suất, hỗ trợ giao lắp tiêu chuẩn miễn phí và trả góp linh hoạt.",
                    "01/01/2027",
                    "4 phút đọc",
                    "/images/banners/hero-appliances-vip.jpg",
                    List.of(
                            "Tivi QLED & OLED giảm sâu 20% – 31%, hình ảnh sắc nét chuẩn rạp tại gia.",
                            "Tủ lạnh Inverter, Máy giặt lồng ngang và Điều hòa giảm 18% – 24%, tiết kiệm điện vượt trội.",
                            "Tặng mã TGDM500K giảm thẳng 500.000đ cho đơn điện máy từ 5.000.000đ."
                    ),
                    List.of(
                            "Đợt Flash Sale Điện tử – Điện lạnh tại Thế Giới Điện Máy tập trung vào các dòng sản phẩm chủ lực được gia đình Việt tin dùng nhất: Tivi thông minh 4K, Tủ lạnh Inverter dung tích lớn, Máy giặt sấy hiện đại và Điều hòa tiết kiệm điện.",
                            "Khách hàng có thể lựa chọn mua thẳng với giá Flash Sale hoặc đăng ký gói trả góp kỳ hạn 6 – 12 tháng trực tiếp trên trang chi tiết sản phẩm. Khoản trả trước và các kỳ đóng hàng tháng đều hỗ trợ thanh toán trực tuyến qua VNPAY nhanh gọn, minh bạch lịch sử đối soát.",
                            "Mọi đơn hàng điện máy lớn đều được hệ thống tự động điều phối từ kho gần nhất, kèm dịch vụ giao hàng và lắp đặt tiêu chuẩn tận nơi hoàn toàn miễn phí."
                    ),
                    "TGDM500K",
                    "Giảm thẳng 500.000đ cho đơn điện máy từ 5.000.000đ",
                    "Xem bảng giá Flash Sale",
                    "/#khuyen-mai-online",
                    true
            ),
            new BlogPostView(
                    "san-voucher-va-thanh-toan-vnpay-nhanh-chong",
                    "ƯU ĐÃI & VOUCHER",
                    "Bí kíp săn mã Voucher cộng dồn & thanh toán trực tuyến an toàn qua VNPAY",
                    "Hướng dẫn chi tiết cách áp dụng mã giảm giá TGDM500K, GIADUNG50 và theo dõi lộ trình giao hàng cũng như bảo hành điện tử Serial/IMEI.",
                    "01/01/2027",
                    "3 phút đọc",
                    "/images/banners/hero-tech-flagship.jpg",
                    List.of(
                            "Nhập mã Voucher ngay tại bước Đặt hàng để xem số tiền giảm trừ tức thì trước khi xác nhận.",
                            "Thanh toán trực tuyến qua cổng VNPAY hỗ trợ thẻ ATM nội địa, tài khoản ngân hàng và mã QR.",
                            "Theo dõi chi tiết trạng thái đơn hàng, mã vận đơn và tra cứu bảo hành điện tử 24/7."
                    ),
                    List.of(
                            "Mua sắm tại Thế Giới Điện Máy không chỉ hưởng giá Flash Sale trực tiếp mà còn có thể áp dụng thêm mã giảm giá (Voucher) tùy theo giá trị đơn hàng. Chỉ cần sao chép mã ưu đãi và dán vào ô Mã giảm giá ở trang Đặt hàng, hệ thống sẽ tự động kiểm tra điều kiện và trừ thẳng vào tổng thanh toán.",
                            "Khi chọn thanh toán qua cổng VNPAY, đơn hàng của bạn sẽ được xác nhận thanh toán tự động ngay sau khi giao dịch thành công mà không cần chờ đối soát thủ công. Sau khi quản trị viên bàn giao đơn cho đơn vị vận chuyển, bạn có thể theo dõi mã vận đơn và nhấn xác nhận đã nhận hàng trực tiếp trong mục Đơn hàng của tôi.",
                            "Toàn bộ thiết bị điện máy chính hãng đều đi kèm mã Serial/IMEI định danh, giúp bạn tra cứu hạn bảo hành và gửi yêu cầu hỗ trợ kỹ thuật mọi lúc trên website."
                    ),
                    "TGDM500K",
                    "Sao chép và nhập mã tại trang Đặt hàng để giảm 500.000đ",
                    "Khám phá sản phẩm ngay",
                    "/products",
                    true
            ),
            new BlogPostView(
                    "chon-dieu-hoa-cho-phong-15-20-m2",
                    "CẨM NANG ĐIỆN LẠNH",
                    "Chọn Điều hòa Inverter cho phòng 15–20 m²: Mát sâu, êm ái và tiết kiệm điện",
                    "Nếu phòng đón nắng chiều hoặc có cửa kính lớn, hãy tính thêm tải nhiệt thực tế để chọn công suất máy lạnh tối ưu và bền bỉ nhất.",
                    "01/01/2027",
                    "4 phút đọc",
                    "/images/guides/air-conditioning.jpg",
                    List.of(
                            "Phòng 15–20 m² tiêu chuẩn phù hợp công suất 1.5 HP (12.000 BTU).",
                            "Phòng có tường hướng Tây, trần cao trên 3.2m hoặc cửa kính lớn nên cân nhắc lên 2.0 HP.",
                            "Ưu tiên máy nén Inverter có chế độ Eco giúp giảm 30% – 45% điện năng hàng tháng."
                    ),
                    List.of(
                            "Chọn đúng công suất điều hòa là yếu tố quan trọng nhất quyết định độ bền máy nén và hóa đơn tiền điện mỗi tháng. Nếu chọn máy thiếu công suất cho phòng 18–20 m² nhiều nắng, máy nén phải chạy hết tải liên tục gây ồn, lâu mát và tốn điện hơn đáng kể.",
                            "Công thức tham khảo nhanh là khoảng 600 BTU cho mỗi mét vuông diện tích tiêu chuẩn. Với phòng ngủ 15–20 m², máy lạnh 1.5 HP Inverter là lựa chọn cân bằng nhất. Trường hợp phòng khách thông bếp hoặc có nhiều thiết bị tỏa nhiệt, bạn nên cộng thêm 20% công suất dự phòng.",
                            "Tại Thế Giới Điện Máy, các dòng điều hòa Inverter đời mới đều đang có suất Flash Sale ưu đãi kèm hỗ trợ lắp đặt chuẩn kỹ thuật và bảo hành chính hãng dài hạn."
                    ),
                    null,
                    null,
                    "Xem các mẫu Điều hòa ưu đãi",
                    "/products?keyword=Điều hòa",
                    true
            ),
            new BlogPostView(
                    "chon-tivi-theo-anh-sang-phong-khach",
                    "CẨM NANG TIVI",
                    "Chọn Tivi OLED hay QLED theo ánh sáng phòng khách gia đình bạn",
                    "Khi xem phim trong phòng tối, hãy chú ý độ sâu màu đen của OLED. Với phòng nhiều ánh sáng tự nhiên, QLED độ sáng cao là điểm cộng lớn.",
                    "01/01/2027",
                    "3 phút đọc",
                    "/images/guides/televisions.jpg",
                    List.of(
                            "Phòng nhiều cửa sổ, ánh sáng ban ngày mạnh: ưu tiên Tivi QLED / Mini LED độ sáng cao.",
                            "Phòng giải trí kín, chuyên xem phim buổi tối: Tivi OLED mang lại độ tương phản tuyệt đối.",
                            "Khoảng cách ngồi 2.5–3m phù hợp kích thước màn hình 55 inch đến 65 inch 4K."
                    ),
                    List.of(
                            "Không gian phòng khách quyết định rất lớn đến trải nghiệm hiển thị thực tế của chiếc Tivi. Một chiếc Tivi có tấm nền chống chói tốt và độ sáng đỉnh cao sẽ giữ hình ảnh luôn sống động kể cả khi bạn xem thể thao vào giữa trưa.",
                            "Ngược lại, nếu gia đình thường quây quần xem phim điện ảnh vào buổi tối, công nghệ điểm ảnh tự phát sáng của Tivi OLED sẽ tái tạo màu đen sâu thẳm và không gặp hiện tượng hở sáng quanh viền phụ đề.",
                            "Bạn có thể sử dụng công cụ So sánh sản phẩm ngay trên Thế Giới Điện Máy để đặt cạnh nhau tối đa 3 mẫu Tivi về giá, kích thước và chính sách bảo hành trước khi quyết định."
                    ),
                    null,
                    null,
                    "Xem bộ sưu tập Tivi 4K",
                    "/products?keyword=Tivi",
                    false
            ),
            new BlogPostView(
                    "do-vi-tri-dat-tu-lanh-va-kich-hoat-bao-hanh",
                    "CẨM NANG NHÀ BẾP",
                    "Đo vị trí đặt Tủ lạnh chuẩn kỹ thuật & kích hoạt bảo hành điện tử Serial",
                    "Ngoài chiều rộng và chiều cao hộc tủ, hãy đo cả bán kính mở cánh cửa và chừa khe thoáng tản nhiệt để tủ lạnh chạy êm và bền bỉ.",
                    "01/01/2027",
                    "3 phút đọc",
                    "/images/guides/refrigerators.png",
                    List.of(
                            "Chừa tối thiểu 5 cm phía sau lưng tủ và 2–3 cm mỗi bên hông để dàn nóng tản nhiệt.",
                            "Kiểm tra kích thước cửa ra vào, thang máy và góc cua hành lang với tủ Side by Side.",
                            "Giữ nguyên tem Serial trên thân máy để tra cứu bảo hành điện tử bất cứ lúc nào."
                    ),
                    List.of(
                            "Nhiều gia đình chỉ đo vừa khít chiều ngang hộc bếp mà quên mất không gian mở cánh cửa 90–120 độ để rút ngăn rau củ và khay đá. Việc đo trước góc mở cửa và chiều sâu tổng thể giúp quá trình giao lắp diễn ra suôn sẻ ngay trong ngày.",
                            "Sau khi kỹ thuật viên kê cân bằng chân tủ, bạn nên để tủ ổn định khoảng 2–4 tiếng trước khi cắm điện giúp dầu máy nén hồi về đúng vị trí, đảm bảo khả năng làm lạnh êm ái lâu dài.",
                            "Mỗi chiếc tủ lạnh bán ra tại Thế Giới Điện Máy đều được ghi nhận số Serial chính xác vào hệ thống hóa đơn, cho phép bạn tra cứu thời hạn bảo hành chính hãng chỉ bằng một lần nhập mã."
                    ),
                    null,
                    null,
                    "Xem các mẫu Tủ lạnh Inverter",
                    "/products?keyword=Tủ lạnh",
                    false
            )
    );

    public List<BlogPostView> allPosts() {
        return POSTS;
    }

    public List<BlogPostView> featuredPosts() {
        return POSTS.stream().filter(BlogPostView::featured).toList();
    }

    public Optional<BlogPostView> findBySlug(String slug) {
        if (slug == null || slug.isBlank()) {
            return Optional.empty();
        }
        return POSTS.stream().filter(p -> p.slug().equals(slug.trim())).findFirst();
    }

    public List<BlogPostView> relatedPosts(String excludeSlug) {
        return POSTS.stream()
                .filter(p -> !p.slug().equals(excludeSlug))
                .limit(3)
                .toList();
    }
}
