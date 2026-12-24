## Bốn kiểu giao diện riêng

- Tách trang Kiểu giao diện trong Cài đặt → Giao diện: Miuix thường, Miuix Glass, Frosted Glass và Liquid Glass.
- Card, bề mặt nhóm, thanh tìm kiếm, điều hướng và hộp thoại đi theo vật liệu được chọn, bất kể dùng hình nền ảnh, shader hoặc không dùng hình nền.
- Frosted Glass dùng bộ render blur riêng, không khúc xạ, với lớp màu phủ độc lập; chuyển hai thanh làm mờ thẻ và độ đục thẻ sang riêng chế độ này, giữ giá trị cũ (độ đục tối đa 80%).
- Liquid Glass giữ component Miuix và bộ render khúc xạ Kyant. Giữ bố cục và cử chỉ gốc, có mẫu kính trực tiếp và cơ chế tương thích cho máy không hỗ trợ shader.

## Hoàn thiện đồng bộ giao diện

- Rà soát bề mặt thẻ, cửa sổ nổi và các nhóm nội dung để áp dụng kiểu kính và thông số đã chọn nhất quán hơn.
- Thanh chỉnh thông số chỉ hiện biểu tượng Reset gốc của Miuix khi giá trị lệch mặc định; căn biểu tượng và giá trị trên cùng hàng.
- Thêm nút nổi Miuix về đầu trang trong danh sách tìm kiếm/khám phá; tự ẩn ở đầu danh sách, đổi vật liệu theo kiểu giao diện hiện tại.

## Phân lớp kính cửa sổ

- Nền bottom sheet, dialog và popup tiếp tục lấy nền trang phía sau; các thẻ và điều khiển bên trong dùng lớp kính đục hơn, không lấy trực tiếp chữ hoặc ảnh từ màn hình phía sau.
- Đồng bộ theo kiểu giao diện hiện tại, màu sáng/tối và Monet; giữ rõ các thành phần đang chọn.
- Nút nổi về đầu tìm kiếm dùng biểu tượng PageUp gốc Miuix, cuộn danh sách mà không buộc mở rộng thanh tìm kiếm.

## Sắp xếp cài đặt và kho tiện ích

- Nền lớn của bottom sheet Liquid Glass dùng chính bộ thông số của giao diện đang chọn; giữ lớp kính đục hơn cho các thành phần bên trong.
- Trang Giao diện chia 4 tab: Màu sắc, Kiểu & nền, Bố cục, Tương tác.
- Trang Trình đọc & giọng AI chia 2 tab; Quản lý mô hình giọng chia Đã tải, Có sẵn, Nguồn giọng khác, giữ tìm kiếm và bộ lọc chung.
- Thay nút nhập link trên Kho tiện ích bằng tải tất cả tiện ích chưa cài của tab đang chọn; xác nhận số lượng, tải tuần tự, theo dõi tiến độ, xem lỗi và dừng sau lượt hiện tại. Vẫn có thể nhập thủ công từ các lối cũ ngoài nút này.
