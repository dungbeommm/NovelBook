<h1 align="center">NovelBook</h1>

<p align="center">
  <a href="https://github.com/dungbeommm/NovelBook/releases/tag/v0.02-beta"><img src="https://img.shields.io/github/v/release/dungbeommm/NovelBook?include_prereleases&style=for-the-badge&label=Beta&color=7c5cff" alt="Latest beta release"></a>
  <a href="LICENSE"><img src="https://img.shields.io/github/license/dungbeommm/NovelBook?style=for-the-badge&label=License&color=0e75b6" alt="License"></a>
</p>

<p align="center"><strong>Đọc truyện theo cách của bạn.</strong></p>

<p align="center">
Đọc truyện trực tuyến, nhập sách EPUB và nghe truyện bằng giọng đọc tổng hợp, trong một ứng dụng Android dùng Kotlin và Jetpack Compose.
</p>

<p align="center"><a href="https://github.com/dungbeommm/NovelBook/releases/tag/v0.02-beta"><strong>⬇ Tải NovelBook beta mới nhất</strong></a></p>

> [!NOTE]
> NovelBook đang ở giai đoạn beta. Bản hiện tại là **0.02 beta**.

## Tính năng

| | |
|---|---|
| 📚 **Đọc truyện trực tuyến** | Duyệt các nguồn truyện, mở chương và lưu tiến độ đọc. |
| 📖 **Đọc sách EPUB** | Nhập sách EPUB, xem mục lục và tiếp tục đọc chương đang dở. |
| 🔊 **Nghe truyện** | Phát giọng đọc tổng hợp, nghe khi chuyển ứng dụng và điều khiển từ thông báo Android. |
| 🗣️ **Giọng đọc ngoại tuyến** | Tải model giọng đọc AI ngoại tuyến (Piper, ViFast, VieNeu, Korva) để nghe trực tiếp trên thiết bị. |
| 🎨 **Giao diện Android hiện đại** | Jetpack Compose Material 3, hỗ trợ giao diện sáng và tối. |
| 🌐 **Nguồn web mở rộng** | Hỗ trợ cài đặt tiện ích mở rộng (extension) và cập nhật bộ lọc chặn quảng cáo. |

## Tải xuống

Tải APK Android tại [GitHub Releases](https://github.com/dungbeommm/NovelBook/releases/tag/v0.02-beta).

Bản beta hiện tại: [NovelBook-v0.02-beta.apk](https://github.com/dungbeommm/NovelBook/releases/download/v0.02-beta/NovelBook-v0.02-beta.apk)

Thiết bị cần Android 8.0 trở lên. APK hiện được build cho ARM64.

## Build

Cần JDK 25, Android SDK 36 và Android Build Tools 36.0.0.

```bash
./gradlew testDebugUnitTest standaloneJavaTests lintDebug assembleDebug
```

APK debug xuất tại `app/build/outputs/apk/debug/`. GitHub Actions kiểm tra các thay đổi trên `main` và tạo bản phát hành có ký khi push tag dạng `v*`. Ví dụ phiên bản `0.02 beta` dùng tag `v0.02-beta`.

## Cấu trúc mã nguồn

Mã ứng dụng nằm trong `app/src/main/java/com/novel/book/app`. Ứng dụng dùng `com.novel.book.app` làm application ID.

| Gói | Chức năng |
|---|---|
| `presentation` | Màn hình, điều hướng, giao diện và chuyển động Compose |
| `model` | Dữ liệu truyện, chương, tiến độ và định danh |
| `engine/sources` | Cấu hình và trích xuất nội dung từ các nguồn web |
| `engine/ebooks` | Nhập sách và đọc EPUB |
| `engine/speech` | Giọng đọc trực tuyến, model giọng đọc AI ngoại tuyến và phát âm thanh |
| `engine/catalog` | Cài đặt và cập nhật bộ phân tích và extension |

## Ghi công (Credits)

- **vBook (Darkrai9x)**: Chuẩn hệ sinh thái tiện ích mở rộng (extension) và danh mục model giọng đọc AI ngoại tuyến ([vbook-settings](https://github.com/Darkrai9x/vbook-settings)).
- Các thành phần mã nguồn mở khác: Piper, ViFast, VieNeu, Korva, QuickJS và Jetpack Compose Material 3.

---

<p align="center">Được xây dựng để việc đọc và nghe truyện liền mạch hơn.</p>
