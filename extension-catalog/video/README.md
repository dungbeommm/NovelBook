# Kho phim mở · NovelBook

Kho ngoài tương thích hợp đồng extension video của NovelBook. Không sửa mã ứng dụng, không cần build lại APK. Các gói chỉ chứa mã JavaScript và metadata; không đóng gói, lưu trữ lại phim hay âm thanh.

## Cài đặt trên NovelBook

1. Mở khóa mục Phim nếu chưa mở: vào Giới thiệu, chạm icon ứng dụng 10 lần (bản #149 trở lên).
2. Vào Tiện ích → menu ba chấm → Nhập tiện ích mở rộng. Dán URL `https://raw.githubusercontent.com/dungbeommm/NovelBook/video-extensions/extension-catalog/video/plugin.json`, chọn **Thêm từ link**.
3. Mở Kho tiện ích → Phim mở · NovelBook; cài gói cần xem, bật tiện ích nếu cần. Có thể tải từng ZIP bằng địa chỉ `path` của [plugin.json](plugin.json) thay vì nhập kho.
4. Vào mục Phim, chọn nguồn, tìm tên phim (có hỗ trợ tìm qua các từ trong mô tả); mở phim và chọn tập.

| Nguồn | Số mục | Ghi chú |
|---|---:|---|
| [Library of Congress](source/loc/SOURCE.md) | 9 | Danh sách phim public domain của thư viện; nhiều phim cổ điển nguyên bản. File lưu trữ khá lớn. |
| [NASA](source/nasa/README.md) | 7 | Phim tài liệu lịch sử Apollo và tư liệu không gian chính thức; hai cỡ MP4. |
| [Internet Archive](source/silent-cinema/SOURCE.md) | 6 | Phim câm 1905–1926, chỉ dùng bản xác nhận không chứa track âm thanh. |

| [Blender Open Movies trực tuyến](source/blender-live/SOURCE.md) | 16 khi kiểm tra | Danh mục phim ngắn trực tiếp API website chính thức; HLS/video MP4, ưu tiên luồng nhẹ. |
| [New Ellijay TV trực tuyến](source/indie-live/SOURCE.md) | 12 khi kiểm tra | Phim phục dựng CC BY-SA, có phim dài 60–74 phút; MP4 360p và HLS. |

**Thử nguồn online:** nếu đã nhập kho, kéo xuống làm mới Kho tiện ích và cài hai nguồn mới. Danh sách và tìm kiếm tải dữ liệu mới từ website; không phải playlist cố định. Mỗi lần mở/tìm dùng một GET metadata, khi phát lấy link mới. Số phim thay đổi theo API. Mạng cloud đo API khoảng 3–14 giây, có truy vấn 503 tạm thời; chọn bản nhẹ hoặc HLS nếu có, không cam kết tốc độ thực trên điện thoại.

Các danh mục được chọn lọc từ nguồn có thông tin quyền rõ ràng; không phải kết quả quét mọi video trên Internet. Phim nguyên ngữ (không quảng cáo có phụ đề Việt). Quyền sử dụng có thể thay đổi theo quốc gia hoặc bản sao; xem liên kết gốc trong từng mục. NASA không bảo trợ tiện ích này. Các file là link trực tiếp từ kho gốc, có thể thay đổi theo máy chủ. Không đăng nhập, không dùng cookie hay vượt cơ chế kiểm soát truy cập.

## Kiểm tra

Ba gói tĩnh cũ: tất cả 22 mục đã được chạy `home/search/detail/toc/chap` qua QuickJS với `novelbook_core.js` của app; ID, tìm kiếm và từ chối ID sai, manifest, host HTTPS, ZIP được kiểm tra. 29 URL MP4 hỗ trợ byte range HTTP 206 và không chuyển hướng; 6 phim câm có track H.264 video-only. Hai gói online mới: QuickJS thật đọc phản hồi API trực tuyến; Blender 16/16 detail/chap/default media (13 MP4 range 206, 3 master/variant HLS HTTP 200); New Ellijay 12/12 detail và MP4 range 206. HLS và các luồng bổ sung được chọn từ metadata nguồn. Trình phát trên thiết bị Android chưa được kiểm thử. SHA-256 của từng ZIP: [SHA256SUMS](SHA256SUMS).

## Ảnh bìa chính thức (v2)

Tất cả 5 tiện ích cập nhật lên v2, dùng `coverUrl` tùy chọn trong metadata phim. Khi kiểm tra có 50 ảnh nguồn thật: LOC 9, NASA 7, Archive 6, Blender 16, New Ellijay 12. Ảnh đều từ metadata/trang chính thức được quyền truy cập, HTTPS, không cần tài khoản, không URL có query hoặc chuyển hướng khác origin; không vẽ bìa phim giả. Các poster/thumbnail có thể có tỷ lệ gốc khác nhau và một mục không có ảnh sẽ dùng nền cục bộ của ứng dụng. ID phim/tập, luồng phát, tác giả và đường dẫn ZIP không đổi. Kéo xuống làm mới kho, cập nhật tiện ích lên v2 để app hỗ trợ ảnh bìa sử dụng; bản app cũ bỏ qua trường tùy chọn.
