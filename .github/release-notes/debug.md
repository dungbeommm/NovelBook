## Bốn kiểu giao diện riêng

- Tách trang Kiểu giao diện trong Cài đặt → Giao diện: Miuix thường, Miuix Glass, Frosted Glass và Liquid Glass.
- Card, bề mặt nhóm, thanh tìm kiếm, điều hướng và hộp thoại đi theo vật liệu được chọn, bất kể dùng hình nền ảnh, shader hoặc không dùng hình nền.
- Frosted Glass dùng bộ render blur riêng, không khúc xạ, với lớp màu phủ độc lập; chuyển hai thanh làm mờ thẻ và độ đục thẻ sang riêng chế độ này, giữ giá trị cũ (độ đục tối đa 80%).
- Liquid Glass giữ component Miuix và bộ render khúc xạ Kyant. Giữ bố cục và cử chỉ gốc, có mẫu kính trực tiếp và cơ chế tương thích cho máy không hỗ trợ shader.

## Hoàn thiện đồng bộ giao diện

- Rà soát bề mặt thẻ, cửa sổ nổi và các nhóm nội dung để áp dụng kiểu kính và thông số đã chọn nhất quán hơn.
- Thanh chỉnh thông số chỉ hiện biểu tượng Reset gốc của Miuix khi giá trị lệch mặc định; căn biểu tượng và giá trị trên cùng hàng.
- Thêm nút nổi Miuix về đầu trang trong danh sách tìm kiếm/khám phá; tự ẩn ở đầu danh sách, đổi vật liệu theo kiểu giao diện hiện tại.
