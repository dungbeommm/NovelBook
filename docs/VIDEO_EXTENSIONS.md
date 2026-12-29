# Video trong NovelBook

## Cài nguồn phim

1. Mở khóa mục **Phim** trong Giới thiệu, rồi vào **Kho tiện ích → Phim → Thêm kho phim** để nhập kho hoặc ZIP nguồn hợp lệ của bạn. Kho phim mặc định không cài sẵn phim mẫu. Nếu một nguồn đã cài bị mờ, bật lại nguồn trong **Tiện ích mở rộng → Phim**.
2. Vào mục **Phim** trên thanh điều hướng, chọn nguồn và tìm phim. Nguồn đã cài trước đó, phim đã lưu và lịch sử xem vẫn được giữ nguyên.
3. Chọn tập. Chạm màn hình để bật hoặc ẩn dock. Kéo thanh thời gian, nhấn nút trước/sau hoặc xoay màn hình. Trong **Tùy chọn phát**, chọn luồng MP4, chất lượng HLS, âm thanh hoặc phụ đề nếu có. Phụ đề mẫu tiếng Việt chỉ giới thiệu phim trong 15,5 giây đầu. Nút **Cửa sổ nổi (PiP)** yêu cầu thiết bị hỗ trợ và quyền hệ thống tương ứng.
4. Nhấn dấu trang ở chi tiết để lưu. Vào **Thư viện → Lọc theo tiến độ → Video đã lưu** hoặc **Lịch sử xem video**. Cũng có thể vào hai tab này từ trang Video. Lịch sử mở thẳng tập và vị trí đã ghi. Phim xem hết được phát lại từ đầu.

Kho mặc định rỗng nằm ở [assets](../app/src/main/assets/video_catalog/plugin.json). Ví dụ **Phim mở Blender** và ZIP/JSON thử nghiệm được giữ riêng trong [test resources](../app/src/test/resources/video_catalog/) cho kiểm thử và phát triển, không đóng gói vào APK mặc định. Tên miền dành riêng `video.novelbook.invalid` dùng cho khóa nội bộ/fixture, không phải địa chỉ truy cập mạng. Phần phát cần kết nối mạng.

## Viết extension

Mẫu đầy đủ gồm [manifest](../examples/open-movies/plugin.json), [dữ liệu](../examples/open-movies/src/films.js), [trang nguồn](../examples/open-movies/src/home.js), [tìm kiếm](../examples/open-movies/src/search.js), [chi tiết](../examples/open-movies/src/detail.js), [danh sách tập](../examples/open-movies/src/toc.js) và [phân giải luồng](../examples/open-movies/src/chap.js).

```json
{
  "metadata": {
    "type": "video", "name": "Phim mở Blender", "version": 1, "author": "NovelBook",
    "source": "https://studio.blender.org/", "locale": "vi_VN",
    "mediaHosts": ["test-streams.mux.dev", "download.blender.org"]
  },
  "script": {
    "home": "home.js", "genre": "genre.js", "search": "search.js", "detail": "detail.js",
    "toc": "toc.js", "chap": "chap.js"
  }
}
```

Đặt `plugin.json` tại gốc ZIP và năm file bắt buộc trong `src/`. Script dùng QuickJS của NovelBook và trả `Response.success(data)` hoặc `Response.error(message)`. Có thể dùng `load("films.js")` để chia sẻ hàm. Không trả cookie, URL có thông tin đăng nhập hay token trong thông báo lỗi, ID, nhãn và dữ liệu mô tả.

| Script | Đối số của execute | Dữ liệu thành công |
| --- | --- | --- |
| home | Không có đối số khi xem tất cả, hoặc categoryId, page khi chọn danh mục | Mảng tối đa 200 phim |
| genre (tùy chọn) | Không có | Mảng tối đa 100 mục, mỗi mục có id duy nhất và name dài 1–80 ký tự |
| search | query, page | Mảng tối đa 200 phim. Client hiện yêu cầu trang 1 |
| detail | filmId | Một phim có id trùng yêu cầu |
| toc | filmId | Mảng 1–2.000 tập theo thứ tự phát, mỗi tập có id và name |
| chap | filmId, episodeId | Object có streams và subtitles tùy chọn, chỉ gọi khi phát hoặc cần lấy lại URL |

### Danh mục trong Khám phá

Khai báo thêm `script.genre` và đóng gói [genre.js](../examples/open-movies/src/genre.js) trong `src/`. Script trả về các mục do nguồn tự chia theo thể loại, quốc gia, năm hoặc bộ sưu tập. ID theo quy tắc ID phim bên dưới. Ví dụ:

```js
function execute() {
    return Response.success([{ id: "comedy", name: "Hài" }, { id: "adventure", name: "Phiêu lưu" }]);
}
```

Khi chọn Hài, ứng dụng gọi `home.js` với `execute("comedy", 1)`. Xem [home.js mẫu](../examples/open-movies/src/home.js). Mục **Tất cả** do ứng dụng thêm và vẫn gọi `execute()`. Tìm kiếm dùng toàn nguồn. Xóa từ khóa để trở lại danh mục đã chọn. Nguồn cũ không khai báo `genre` tiếp tục chạy như trước. Nếu script danh mục lỗi, người dùng vẫn xem được trang chủ và có thể thử lại.

### Dữ liệu phim

Một phim gồm `id`, `name`, tùy chọn `author` và `description`. ID phim và ID tập dùng 1–120 ký tự ASCII, bắt đầu bằng chữ, số, gạch dưới hoặc gạch nối, cho phép dấu chấm từ ký tự thứ hai. ID phải duy nhất trong danh sách và ổn định khi đổi CDN hoặc khi URL ký hết hạn. Duy trì cùng đường dẫn ZIP khi cập nhật tiện ích. App dùng mã tiện ích, mã phim và mã tập làm khóa lưu vị trí. Dữ liệu này nằm trong thư viện video cục bộ, tách khỏi tiến độ đọc/nghe, sao lưu truyện và tải truyện offline.

Ví dụ rút gọn của `chap.js` cho một tập cố định

```js
function execute(filmId, episodeId) {
    if (filmId !== "bunny" || episodeId !== "bunny") return Response.error("Không có tập");
    return Response.success({
        streams: [{
            label: "HLS · Tự động", format: "hls",
            url: "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
            headers: { "Accept": "*/*" }
        }],
        subtitles: [{
            label: "Giới thiệu", language: "vi",
            vtt: "WEBVTT\n\n00:00:01.000 --> 00:00:05.000\nBig Buck Bunny\n"
        }]
    });
}
```

- Trả 1–16 luồng `mp4` hoặc `hls`. Luồng đầu tiên được chọn mặc định. HLS tự thích ứng, lựa chọn thủ công lấy từ track thực tế do Media3 công bố. Không khai báo độ phân giải suy đoán. Audio đa ngôn ngữ lấy từ track tích hợp.
- Tối đa 16 phụ đề WebVTT. Mỗi mục có `language`, `label` và đúng một trường `url` HTTPS hoặc `vtt` chứa nội dung UTF-8, tối đa 128.000 ký tự. Không tự tải phụ đề trái phép.
- Khai báo 1–16 hostname cụ thể trong `metadata.mediaHosts`, bao gồm API metadata, CDN, các playlist, segment và phụ đề. Chỉ HTTPS cổng 443. Chặn địa chỉ nội bộ, userinfo, fragment và chuyển hướng khác origin. Giới hạn ba lần chuyển hướng. Header được phép gồm Accept, Accept-Language, User-Agent, Origin và Referer. Hai trường cuối cũng cần đúng host cho phép và không có query. Header luồng chỉ được gắn cho host của luồng đó.
- Bridge video chỉ cho phép đọc metadata bằng GET, xử lý HTML và lấy User-Agent. Không hỗ trợ WebView, cookie, WebSocket, DRM, đăng nhập hoặc JavaScript trong quá trình giải mã. Mỗi lần gọi có tối đa 12 request, mỗi phản hồi tối đa 2 MiB. Nguồn phải có quyền phát.
- HTTP 401, 403 hoặc 410 khi phát được xử lý bằng một lần gọi lại chap với cùng ID, không đổi quyền truy cập. Khi vẫn lỗi, app hiện thông báo và chờ thao tác thử lại. URL tạm thời không được ghi vào lịch sử.
- Để tạo lại fixture phát triển, chạy `python3 scripts/pack_video_sample.py` từ thư mục gốc; đầu ra chỉ nằm trong test resources. Khi có quyền phát hành nguồn riêng, đặt ZIP tại HTTPS do bạn kiểm soát, khai báo URL ZIP trong catalog rồi nhập URL JSON vào Kho tiện ích. Không cần thay kho bên thứ ba.

## Nguồn và giấy phép

- [Big Buck Bunny](https://peach.blender.org/about/), © 2008 Blender Foundation / [www.bigbuckbunny.org](https://www.bigbuckbunny.org/). [Luồng HLS mẫu của Mux](https://test-streams.mux.dev/).
- [Sintel](https://durian.blender.org/about/), © 2010 Blender Foundation / [www.sintel.org](https://www.sintel.org/). [Trailer MP4 gốc](https://download.blender.org/durian/trailer/) ở 480p, 720p và 1080p.
- Hai dự án phim áp dụng [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/). Gói mẫu trỏ đến luồng công khai, không đóng gói lại phim. Chú thích tiếng Việt được viết riêng cho ví dụ. Mã nguồn tham khảo chỉ được dùng để đối chiếu ý tưởng phân giải luồng theo ID, không nhập mã hoặc danh mục từ đó.

## Kiểm thử

[VideoTest](../app/src/test/java/com/novel/book/app/video/VideoTest.kt) kiểm tra ZIP → cài → tải lại store → QuickJS → danh sách, tìm, chi tiết, tập và luồng. Các ca khác kiểm tra điều kiện PiP, khóa lưu, URL, header, lỗi mạng và retry. Đây là kiểm thử JVM.

Trên máy thật, thử lần lượt đổi chất lượng giữa lúc tua, mở PiP rồi quay lại và đóng PiP, chuyển ứng dụng khi tạm dừng, mất mạng rồi thử lại, thoát tập và vào lại từ lịch sử, chuyển tập khi còn buffering. Kiểm tra TTS đang phát khi chỉ duyệt phim, chuyển audio focus lúc bắt đầu xem, thử giao diện thường lẫn các chế độ kính. Đo dropped frames, bộ nhớ và thời gian khởi phát trên thiết bị trước khi kết luận hiệu năng.
