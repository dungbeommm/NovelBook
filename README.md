# NovelBook

NovelBook là ứng dụng Android để **đọc truyện tranh, nghe truyện chữ và nhập sách EPUB**. Bạn có thể tìm truyện từ các nguồn được hỗ trợ, lưu vào Thư viện và tiếp tục đọc hoặc nghe từ vị trí đã lưu.

**[Tải bản chính thức](https://github.com/dungbeommm/NovelBook/releases/latest)** · [Tải Debug OTA](https://github.com/dungbeommm/NovelBook/releases/tag/debug-latest) · [Kênh Telegram](https://t.me/novelbook_app) · [Báo lỗi trên GitHub](https://github.com/dungbeommm/NovelBook/issues)

## Ảnh giao diện

<table>
  <tr>
    <th>Trang chủ</th>
    <th>Thư viện</th>
    <th>Trình phát</th>
  </tr>
  <tr>
    <td><img src="docs/previews/trang-chu.jpg" alt="Trang chủ và hộp thoại mở truyện từ liên kết" width="220"></td>
    <td><img src="docs/previews/thu-vien.jpg" alt="Thư viện truyện đã lưu và sách EPUB" width="220"></td>
    <td><img src="docs/previews/trinh-phat.jpg" alt="Trình phát dọc và các nút điều khiển" width="220"></td>
  </tr>
</table>

<details>
<summary>Xem tìm kiếm, nhập EPUB và trình phát ngang</summary>

<table>
  <tr>
    <th>Tìm kiếm</th>
    <th>Nhập EPUB</th>
    <th>Theo dõi lời truyện</th>
  </tr>
  <tr>
    <td><img src="docs/previews/tim-kiem.jpg" alt="Màn hình tìm truyện theo nguồn" width="220"></td>
    <td><img src="docs/previews/thu-vien-epub.jpg" alt="Hộp thoại cho phép nghe EPUB ngay hoặc lưu vào Thư viện" width="220"></td>
    <td><img src="docs/previews/trinh-phat-noi-dung.jpg" alt="Câu đang phát được làm nổi bật trong lời truyện" width="220"></td>
  </tr>
</table>

<img src="docs/previews/trinh-phat-ngang-noi-dung.jpg" alt="Lời truyện và điều khiển phát trong bố cục ngang" width="620">

</details>

## Cài đặt

APK phát hành yêu cầu **Android 8.0 (API 26) trở lên** và thiết bị hỗ trợ **ARM64 (`arm64-v8a`)**.

| Bản | Tệp để tải | Tên gói |
| --- | --- | --- |
| [Chính thức](https://github.com/dungbeommm/NovelBook/releases/latest) | `NovelBook-v*.apk` trong **Assets** | `com.novel.book.app` |
| [Debug OTA](https://github.com/dungbeommm/NovelBook/releases/tag/debug-latest) | `NovelBook-debug-*.apk` có số bản dựng cao nhất | `com.novel.book.app.debug` |

Mở tệp APK để cài đặt. Nếu Android yêu cầu, cho phép trình duyệt hoặc ứng dụng quản lý tệp đang dùng cài APK. Hai bản có thể cài song song và lưu dữ liệu riêng. Bạn có thể chuyển thư viện và tiến độ qua bản sao lưu JSON.

## Bắt đầu sử dụng

1. **Thêm nguồn truyện web.** Mở **Bắt đầu nhanh** hoặc vào **Cài đặt → Tiện ích mở rộng**. Cài và bật một tiện ích đúng loại truyện bạn muốn dùng. Bạn cũng có thể nhập tệp tiện ích đã có.
2. **Mở truyện.** Dùng **Tìm kiếm** để chọn nguồn và tìm theo tên hoặc tác giả. Nếu đã có liên kết, dùng nút **Dán liên kết** trên Trang chủ. Kết quả tìm kiếm và liên kết mở được phụ thuộc vào tiện ích.
3. **Chọn chương và lưu tiến độ.** Mở một chương từ trang chi tiết. Thêm truyện vào **Thư viện** để tìm lại và tiếp tục từ lần trước.
4. **Nghe một tệp EPUB.** Vào **Thư viện → Nhập EPUB**, chọn tệp trên máy rồi nghe ngay hoặc lưu vào Thư viện. Tính năng này dùng tệp trên thiết bị và không cần cài nguồn web.

## Tính năng

### Tìm truyện và quản lý thư viện

- Xem đề xuất truyện tranh và truyện audio trên Trang chủ. Chọn nguồn và danh mục đề xuất theo từng loại truyện.
- Tìm truyện từ các tiện ích đã bật hoặc mở trực tiếp từ liên kết. Xem thông tin truyện và tìm chương trong mục lục.
- Lưu truyện tranh, truyện chữ và EPUB trong cùng một Thư viện. Lọc theo loại truyện hoặc tiến độ để tìm nhanh nội dung đang theo dõi.

### Đọc truyện tranh

- Đọc theo kiểu **cuộn** hoặc **lật trang**, có cuộn tự động và tùy chọn ẩn thanh trạng thái khi đọc.
- Khi một nguồn yêu cầu đăng nhập, mở web nguồn trong trình duyệt của ứng dụng. Trình đọc có thể dùng phiên đăng nhập đó để tải ảnh chương.
- Nếu tiện ích trả về liên kết chương cho trình đọc của nguồn, NovelBook có thể mở liên kết đó trong trình duyệt.

### Nghe truyện chữ và EPUB

- Nghe nền, đổi chương từ mini player hoặc điều khiển phát bằng thông báo Android. Chỉnh tốc độ, hẹn giờ dừng và xem câu đang được đọc.
- Dùng giọng hệ thống Android, giọng từ tiện ích hoặc tải mô hình ngoại tuyến như **Piper, ViFast, VieNeu, VieNeu Nano, Supertonic và Korva**.
- Nghe thử giọng và tạo quy tắc phát âm cho tên riêng, từ viết tắt hoặc thuật ngữ. Một số giọng trực tuyến cần kết nối mạng hoặc phần cấu hình riêng.
- EPUB đã nhập có thể mở từ tệp cục bộ khi mất mạng. Để nghe ngoại tuyến, hãy chọn giọng đã có trên thiết bị và có khả năng chạy ngoại tuyến.

### Giao diện, trình duyệt và dữ liệu

| Mục | Bạn có thể làm gì |
| --- | --- |
| **Giao diện** | Chọn sáng, tối hoặc theo hệ thống, bật màu động Monet, đổi icon ứng dụng, phông chữ và hình nền, tùy chỉnh mini player và bố cục trình phát. Miuix Glass có trên thiết bị tương thích. |
| **Trình duyệt & kết nối** | Mở web nguồn, quản lý lịch sử và cookie, bật chặn quảng cáo và quản lý bộ lọc. Tùy chọn tự mở hộp thoại dán liên kết mặc định tắt. |
| **Thống kê** | Xem số chương đã đọc hoặc nghe và thời gian nghe theo ngày, tuần, tháng. |
| **Lưu trữ** | Xem dung lượng EPUB, mô hình giọng, ảnh bìa và bộ nhớ đệm. Có thể dọn dữ liệu đệm từ Cài đặt. |
| **Đồng bộ & sao lưu** | Xuất hoặc nhập bản sao lưu JSON, hoặc sao lưu và khôi phục qua thư mục dữ liệu riêng của ứng dụng trên Google Drive. Chỉ cần đăng nhập Google khi dùng tính năng Drive. |
| **Cập nhật ứng dụng** | Kiểm tra bản mới trên GitHub từ Cài đặt. Bản chính thức và Debug OTA dùng kênh tương ứng. |

### Tính năng đang thử nghiệm

Nhánh [`release/debug-ota`](https://github.com/dungbeommm/NovelBook/tree/release/debug-ota) dùng để thử các thay đổi trước khi phát hành chính thức. Các bản gần đây có **Nhật ký ứng dụng** để chọn khoảng thời gian và xuất ZIP, bản xem trước khi chỉnh tỷ lệ giao diện, cùng phản hồi nhấn kiểu miuix ở các nút và hàng cài đặt. Xem nội dung từng bản tại [Debug OTA](https://github.com/dungbeommm/NovelBook/releases/tag/debug-latest).

## Phát triển

NovelBook dùng **Kotlin, Jetpack Compose và Miuix**. Nhánh `main` là mã nguồn của bản chính thức. Cấu hình CI hiện dùng **JDK 25**, **Android SDK 37.2** và **Build Tools 36.0.0**.

```bash
git clone https://github.com/dungbeommm/NovelBook.git
cd NovelBook
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest :app:lintDebug
```

APK debug cục bộ nằm tại `app/build/outputs/apk/debug/app-debug.apk`. Bạn có thể theo dõi các bản dựng tại [GitHub Actions](https://github.com/dungbeommm/NovelBook/actions). Tính năng Google Drive trên bản tự build cần cấu hình OAuth cho tên gói và chữ ký của bản đó.

| Thư mục | Nội dung |
| --- | --- |
| [`app/src/main/java/com/novel/book/app/presentation`](app/src/main/java/com/novel/book/app/presentation) | Màn hình, điều hướng, trình phát và trạng thái giao diện |
| [`app/src/main/java/com/novel/book/app/engine`](app/src/main/java/com/novel/book/app/engine) | Nguồn web, EPUB, giọng đọc, tiện ích và sao lưu |
| [`app/src/standard`](app/src/standard) · [`app/src/miuixPreview`](app/src/miuixPreview) | Thành phần giao diện Miuix thường và Miuix Glass |
| [`tts/`](tts) | Các mô-đun tích hợp bộ máy giọng đọc |

## Báo lỗi và đóng góp

Khi [mở issue](https://github.com/dungbeommm/NovelBook/issues), ghi rõ bản chính thức hay Debug OTA, số phiên bản, thiết bị và phiên bản Android. Mô tả các bước tái hiện và gửi kèm ảnh hoặc log nếu có. Nếu lỗi chỉ xảy ra với một nguồn truyện, ghi thêm tên và phiên bản tiện ích đó. Có thể gửi thay đổi mã nguồn qua pull request.

## Ghi công

- **NovelBook** do [dungbeommm và các cộng tác viên](https://github.com/dungbeommm/NovelBook/graphs/contributors) phát triển. Cảm ơn [vBook](https://github.com/Darkrai9x/vbook-settings) vì định dạng tiện ích và danh mục giọng đọc.
- **Giao diện** sử dụng [Miuix](https://github.com/compose-miuix-ui/miuix), [Jetpack Compose](https://developer.android.com/develop/ui/compose) và [Android Liquid Glass](https://github.com/Kyant0/AndroidLiquidGlass). Biểu tượng và hiệu ứng trình phát có phần lấy từ [Melox](third_party/melox/README.md). Một số thay đổi giao diện và nhật ký ở nhánh Debug OTA tham khảo [KeiHome](https://github.com/hosizoraru/KeiHome).
- **Giọng đọc** tích hợp [Piper](https://github.com/OHF-Voice/piper1-gpl), [ViFastTTS](https://github.com/vifast-oss/ViFastTts), [VieNeu-TTS](https://github.com/pnnbao97/VieNeu-TTS), [Supertonic](https://github.com/supertone-oss-archive/supertonic) và [KorvaTTS](https://github.com/dogenthq/KorvaTTS).
- **Thư viện** dùng [QuickJS](https://bellard.org/quickjs/) qua [quickjs-kt](https://github.com/dokar3/quickjs-kt) để chạy tiện ích. [OkHttp](https://github.com/square/okhttp), [jsoup](https://jsoup.org/) và [Coil](https://github.com/coil-kt/coil) hỗ trợ tải dữ liệu, phân tích HTML và hiển thị ảnh.

<details>
<summary>Các thư viện, thành phần native và phông chữ khác</summary>

- Nền tảng Android và Kotlin gồm [AndroidX](https://developer.android.com/jetpack/androidx), [Kotlin Coroutines](https://github.com/Kotlin/kotlinx.coroutines) và [Kotlin Serialization](https://github.com/Kotlin/kotlinx.serialization).
- Các thành phần tích hợp gồm [Cronet](https://developer.android.com/develop/connectivity/cronet), [Dexmaker](https://github.com/linkedin/dexmaker), [MNN](https://github.com/alibaba/MNN), [ncnn](https://github.com/Tencent/ncnn) và [Google Identity](https://developers.google.com/identity).
- Phông chữ đi kèm gồm [Be Vietnam Pro](https://github.com/bettergui/BeVietnamPro) và [Source Serif 4](https://github.com/adobe-fonts/source-serif).

</details>

## Giấy phép và quyền riêng tư

Xem ghi chú và giấy phép đi kèm của [Miuix](app/src/main/assets/licenses/miuix-about.txt), [Melox](third_party/melox/LICENSE), [KeiHome trên nhánh Debug OTA](https://github.com/dungbeommm/NovelBook/blob/release/debug-ota/app/src/main/assets/licenses/KeiHome-Apache-2.0.txt) và [phông chữ đi kèm](app/src/main/assets/font-licenses).

[Đọc chính sách quyền riêng tư và điều khoản](https://dungbeommm.github.io/privacy.html).
