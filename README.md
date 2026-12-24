# NovelBook

NovelBook là ứng dụng Android để đọc và nghe truyện từ nguồn web, nhập sách EPUB và theo dõi tiến độ trong một thư viện chung. Ứng dụng dùng Kotlin, Jetpack Compose và Miuix, với bố cục cho màn hình dọc và ngang.

**[Tải NovelBook v0.25](https://github.com/dungbeommm/NovelBook/releases/tag/v0.25)** · [Các bản phát hành](https://github.com/dungbeommm/NovelBook/releases) · [Báo lỗi](https://github.com/dungbeommm/NovelBook/issues)

## Xem trước

<table>
  <tr>
    <th>Thư viện</th>
    <th>Tìm kiếm</th>
    <th>Trình phát</th>
  </tr>
  <tr>
    <td><img src="docs/previews/thu-vien.jpg" alt="Danh sách truyện đã lưu và sách EPUB" width="220"></td>
    <td><img src="docs/previews/tim-kiem.jpg" alt="Tìm truyện theo tên, tác giả hoặc liên kết" width="220"></td>
    <td><img src="docs/previews/trinh-phat.jpg" alt="Trình phát dọc với ảnh bìa và nút điều khiển" width="220"></td>
  </tr>
</table>

<details>
<summary>Xem thêm 5 màn hình dọc</summary>

<table>
  <tr>
    <th>Mở từ liên kết</th>
    <th>Chi tiết truyện</th>
    <th>Nhập EPUB</th>
  </tr>
  <tr>
    <td><img src="docs/previews/trang-chu.jpg" alt="Trang chủ với đề xuất và hộp thoại mở truyện từ liên kết" width="220"></td>
    <td><img src="docs/previews/chi-tiet-truyen.jpg" alt="Thông tin truyện, tiến độ nghe và mục lục" width="220"></td>
    <td><img src="docs/previews/thu-vien-epub.jpg" alt="Hộp thoại nhập EPUB thành công với các nút nghe ngay và lưu vào thư viện" width="220"></td>
  </tr>
</table>

<table>
  <tr>
    <th>Theo dõi nội dung</th>
    <th>Cài đặt</th>
  </tr>
  <tr>
    <td><img src="docs/previews/trinh-phat-noi-dung.jpg" alt="Trình phát dọc làm nổi bật đoạn văn đang nghe" width="220"></td>
    <td><img src="docs/previews/cai-dat.jpg" alt="Các mục giao diện, giọng đọc, thống kê và sao lưu" width="220"></td>
  </tr>
</table>

</details>

### Trình phát ở chế độ ngang

<table>
  <tr>
    <th>Trình phát ngang</th>
    <th>Theo dõi nội dung ở chế độ ngang</th>
  </tr>
  <tr>
    <td><img src="docs/previews/trinh-phat-ngang.jpg" alt="Ảnh bìa bên trái và điều khiển phát bên phải" width="350"></td>
    <td><img src="docs/previews/trinh-phat-ngang-noi-dung.jpg" alt="Đoạn văn bên trái và điều khiển phát bên phải" width="350"></td>
  </tr>
</table>

## NovelBook làm được gì?

- **Tìm và đọc truyện.** Tìm theo tên hoặc tác giả, duyệt theo nguồn và thể loại, hoặc dán liên kết để mở truyện. Trang chi tiết có thông tin truyện, mục lục và tìm chương theo tên hoặc số chương. Thư viện lưu truyện và tiến độ để bạn nghe tiếp.
- **Nhập EPUB.** Chọn tệp EPUB trên máy, xem bìa và mục lục sau khi nhập, rồi nghe ngay hoặc lưu sách vào thư viện. EPUB đã nhập có thể mở ngoại tuyến. Muốn nghe khi mất mạng, hãy chọn giọng đọc có thể chạy trên thiết bị.
- **Nghe và điều khiển phát.** Nghe khi chuyển ứng dụng, dùng mini player hoặc điều khiển từ thông báo Android. Có chế độ xem lời truyện theo câu, đổi chương, chỉnh tốc độ và độ cao giọng, đặt hẹn giờ tắt.
- **Chọn giọng đọc.** Dùng giọng hệ thống Android, các nguồn giọng trực tuyến hoặc tải mô hình ngoại tuyến như Piper, ViFast, VieNeu và Korva. Một số nguồn trực tuyến cần Internet hoặc cấu hình API riêng. Bạn cũng có thể thêm quy tắc phát âm cho các từ hay tên riêng.
- **Xem thống kê.** Theo dõi số chương hoặc thời gian nghe theo ngày, tuần và tháng, kèm số liệu theo từng truyện.
- **Sao lưu và khôi phục.** Xuất dữ liệu sang JSON hoặc dùng Google Drive để sao lưu thư viện, lịch sử, tiến độ và các cài đặt được hỗ trợ. Bản sao trên Drive nằm trong thư mục dữ liệu riêng của NovelBook. Đăng nhập Google là tùy chọn.
- **Tùy chỉnh giao diện và nguồn truyện.** Chọn Miuix thường hoặc Miuix Glass trên thiết bị tương thích, chỉnh màu và bố cục trình phát. Có thể cài tiện ích để mở thêm nguồn truyện và quản lý bộ lọc chặn quảng cáo trong trình duyệt của ứng dụng.

## Cài đặt

Tải `NovelBook-v0.25.apk` trong phần **Assets** của bản phát hành. APK được build cho **ARM64 (`arm64-v8a`)** và yêu cầu **Android 8.0 trở lên**. Nếu Android yêu cầu, cấp quyền cài ứng dụng từ nguồn bạn dùng để mở tệp APK.

Bản release dùng package `com.novel.book.app`. Bản debug từ nhánh `ui/miuix` dùng `com.novel.book.app.debug` để cài thử song song với release.

## Phát triển

Nhánh [`ui/miuix`](https://github.com/dungbeommm/NovelBook/tree/ui/miuix) chứa giao diện Miuix và các thay đổi đang phát triển. Với nhánh này, workflow hiện dùng JDK 25, Android SDK 37.2 và Build Tools 36.0.0.

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest :app:lintDebug
```

APK debug nằm trong `app/build/outputs/apk/debug/`. Có thể lấy build CI từ artifact **NovelBook-Miuix-debug** trong [GitHub Actions](https://github.com/dungbeommm/NovelBook/actions/workflows/android.yml). Workflow phát hành dùng tag dạng `v*` khớp với `versionName` và ký bằng keystore release được cấu hình trong Actions Secrets.

| Vị trí | Nội dung |
|---|---|
| `app/src/main/java/com/novel/book/app/presentation` | Màn hình, điều hướng, trình phát và trạng thái giao diện |
| `app/src/main/java/com/novel/book/app/model` | Mô hình truyện, chương, nguồn và tiến độ |
| `app/src/main/java/com/novel/book/app/engine` | Đọc nguồn web, EPUB, giọng đọc, tiện ích và Google Drive |
| `app/src/standard`, `app/src/miuixPreview` | Thành phần giao diện Miuix thường và Miuix Glass |

## Ghi công và quyền riêng tư

- [NovelBook gốc](https://github.com/dungbeommm/NovelBook) của **dungbeommm**.
- **NovelBook**, định dạng tiện ích mở rộng và danh mục giọng đọc ngoại tuyến.
- [Miuix](https://github.com/miuix-kotlin-multiplatform/miuix), Jetpack Compose, QuickJS và các dự án giọng đọc được tích hợp.
- [Chính sách quyền riêng tư và điều khoản](https://dungbeommm.github.io/privacy.html).

### Giấy phép thư viện và nguồn phát hành

Mã nguồn NovelBook do các chủ quyền của dự án cấp phép theo **GNU General Public License version 3 (GPL-3.0-only)**. Xem [LICENSE](LICENSE). Mã, thư viện và tài nguyên bên thứ ba giữ giấy phép và thông báo bản quyền tương ứng; GPL không thay thế điều khoản riêng của mô hình giọng đọc và các tài nguyên khác.

Xem [ghi công bên thứ ba](THIRD_PARTY_NOTICES.md) và [checklist giấy phép](docs/licensing/RELEASE_CHECKLIST.md) để đối chiếu nguồn và các điều khoản còn cần xác minh.
