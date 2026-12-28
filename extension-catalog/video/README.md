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

Các danh mục được chọn lọc từ nguồn có thông tin quyền rõ ràng; không phải kết quả quét mọi video trên Internet. Phim nguyên ngữ (không quảng cáo có phụ đề Việt). Quyền sử dụng có thể thay đổi theo quốc gia hoặc bản sao; xem liên kết gốc trong từng mục. NASA không bảo trợ tiện ích này. Các file là link trực tiếp từ kho gốc, có thể thay đổi theo máy chủ. Không đăng nhập, không dùng cookie hay vượt cơ chế kiểm soát truy cập.

## Kiểm tra

Tất cả 22 mục đã được chạy `home/search/detail/toc/chap` qua QuickJS với `novelbook_core.js` của app; ID, tìm kiếm và từ chối ID sai, manifest, host HTTPS, ZIP được kiểm tra. 29 URL MP4 hỗ trợ byte range HTTP 206 và không chuyển hướng; 6 phim câm có track H.264 video-only. Trình phát trên thiết bị Android chưa được kiểm thử. SHA-256 của từng ZIP: [SHA256SUMS](SHA256SUMS).
