# Chọn địa chỉ Việt Nam

Áp dụng cho trang đặt hàng, đổi quà giao tận nơi và địa chỉ mặc định trong hồ sơ khách.

## Cách sử dụng

1. Chọn **Tỉnh / Thành phố**.
2. Chọn **Phường / Xã** trong tỉnh/thành vừa chọn; danh mục có cả các đặc khu.
3. Nhập **Địa chỉ cụ thể**: số nhà, tên đường, tòa nhà, thôn/ấp.
4. Kiểm tra dòng địa chỉ đầy đủ được ghép bên dưới.

Đổi tỉnh/thành sẽ xóa lựa chọn phường/xã trước đó. Địa chỉ đã lưu theo mẫu mới được điền sẵn khi mở lại. Địa chỉ cũ chưa nhận diện được vẫn được hiển thị để khách chọn lại; không tự suy đoán phường/xã từ dữ liệu lịch sử. Trong hồ sơ, nếu chưa sửa địa chỉ thì vẫn giữ giá trị cũ; có thể xóa địa chỉ mặc định bằng nút riêng. Nhận quà tại cửa hàng không yêu cầu nhập địa chỉ giao.

## Dữ liệu

- Snapshot tải ngày **02/01/2027** từ [Province Open API phiên bản 2](https://provinces.open-api.vn/), endpoint [danh mục hai cấp](https://provinces.open-api.vn/api/v2/?depth=2).
- Có **34 tỉnh/thành và 3.321 đơn vị cấp xã**, gồm phường, xã và đặc khu. Đối chiếu mô hình với [danh sách công bố trên Cổng Thông tin điện tử Chính phủ](https://xaydungchinhsach.chinhphu.vn/danh-sach-3321-don-vi-hanh-chinh-cap-xa-tai-34-tinh-thanh-sau-sap-xep-sap-nhap-119250710102358656.htm).
- Snapshot cộng đồng, không phải kết nối trực tiếp hay cập nhật thời gian thực từ cơ sở dữ liệu nhà nước.
- Tệp `src/main/resources/static/js/data/vietnam-addresses.json` chỉ lưu mã, tên tỉnh/thành và danh sách phường/xã trực thuộc. Trình duyệt và máy chủ dùng chung tệp này; không gọi API bên ngoài khi người dùng điền địa chỉ.

## Kiểm tra và lưu trữ

`VietnamAddressBook` kiểm tra tỉnh/thành tồn tại, phường/xã thuộc đúng tỉnh, độ dài địa chỉ cụ thể và giới hạn 255 ký tự của địa chỉ đầy đủ. Tên địa phương được lấy từ danh mục tại máy chủ, không tin chuỗi địa chỉ đầy đủ được sửa từ trình duyệt khi đã gửi các trường cấu trúc.

Mẫu mới gửi `structuredAddress`, `provinceCode`, `wardCode`, `streetAddress`. Máy chủ ghép thành `địa chỉ cụ thể, phường/xã, tỉnh/thành` rồi lưu vào cột địa chỉ hiện có của hồ sơ, đơn hàng hoặc lượt đổi quà. Không cần migration database. Địa chỉ của đơn/lượt đổi đã tạo không bị thay đổi khi sửa hồ sơ.

Các luồng nội bộ và client cũ chỉ gửi chuỗi địa chỉ vẫn được tiếp nhận theo kiểm tra hiện có. Khi biểu mẫu mới gửi lựa chọn địa phương, máy chủ luôn kiểm tra và ghép lại từ mã.

Khi cập nhật snapshot, kiểm tra số lượng, mã không trùng và quan hệ tỉnh/phường; chạy lại kiểm thử Java/JavaScript trước khi build Docker.
