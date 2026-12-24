# Giấy phép và ghi công bên thứ ba

Phạm vi: NovelBook Debug #116, commit [d5308acd](https://github.com/dungbeommm/NovelBook/tree/d5308acdb0c09fc3f9189d0e7ed774a608e947e9). Đây là danh mục ghi công và tình trạng kiểm tra, không phải tuyên bố đã hoàn tất kiểm toán tuân thủ. Mã NovelBook được cấp phép GPL-3.0-only theo [LICENSE](LICENSE); các thành phần bên thứ ba vẫn mang giấy phép riêng.

## Giao diện và tài nguyên đã xác định

| Thành phần | Giấy phép | Nguồn / vị trí |
| --- | --- | --- |
| Miuix 0.9.5-rc06 | Apache-2.0 | [Miuix](https://github.com/compose-miuix-ui/miuix), module `miuix-glass-kyant` sửa lớp render, component/biểu tượng và hiệu ứng nền Giới thiệu; [LICENSE](miuix-glass-kyant/LICENSE) |
| AndroidLiquidGlass Backdrop 2.0.2 | Apache-2.0 | [Kyant0](https://github.com/Kyant0/AndroidLiquidGlass); renderer kính và component LiquidBottomTabs/LiquidBottomTab/LiquidButton đã thích nghi; [LICENSE](app/src/main/assets/licenses/AndroidLiquidGlass-Apache-2.0.txt) |
| Kyant Shapes 1.2.1 | Apache-2.0 (giấy phép dự án upstream) | [Shapes](https://github.com/Kyant0/Shapes); phụ thuộc module kính |
| Melox | GPL-3.0 | Inefy-03 và các cộng tác viên; 8 vector `melox_player_*.xml`, DynamicFlowBackground, DynamicFlowDitherPainter, PlaybackBitmapBlur. [Nguồn chính xác và giấy phép](third_party/melox/README.md) |
| KeiHome | Apache-2.0 (mã gốc KeiHome, không đổi giấy phép mọi thành phần của dự án đó) | [KeiHome](https://github.com/hosizoraru/KeiHome); [NOTICE](app/src/main/assets/licenses/KeiHome-NOTICE.txt) và [LICENSE](app/src/main/assets/licenses/KeiHome-Apache-2.0.txt) |
| Be Vietnam Pro / Source Serif 4 | SIL OFL-1.1 | [Font licenses](app/src/main/assets/font-licenses/) |

Miuix, Kyant và KeiHome giữ giấy phép Apache riêng. Việc dùng GPL-3.0 từ Melox trong ứng dụng kết hợp cần giải quyết nghĩa vụ GPL khi phân phối, không chỉ ghi công. Toàn văn GPL-3.0 và thông báo nguồn Melox được bổ sung vào assets để đóng gói trong bản APK tiếp theo.

## Bộ máy giọng đọc: giấy phép upstream tham khảo

Các dự án sau xuất hiện trong mục Ghi công. Đây là giấy phép **mã nguồn upstream được công bố**, không khẳng định bin nhúng được biên dịch từ bản đó hoặc model đi kèm dùng giấy phép giống hệt.

| Dự án | Giấy phép upstream | Nguồn |
| --- | --- | --- |
| Piper hiện hành | GPL-3.0-or-later | [Điều khoản engine và model](https://github.com/OHF-Voice/piper1-gpl/blob/main/docs/LICENSING.md) |
| ViFastTTS | MIT hoặc Apache-2.0 | [ViFastTTS](https://github.com/vifast-oss/ViFastTts) |
| VieNeu-TTS | Apache-2.0 đối với repo mã nguồn mở | [LICENSE](https://github.com/pnnbao97/VieNeu-TTS/blob/main/LICENSE) |
| Supertonic | MIT (code), model có điều khoản riêng | [LICENSE](https://github.com/supertone-oss-archive/supertonic/blob/main/LICENSE) |
| KorvaTTS | Apache-2.0 đối với mã | [KorvaTTS](https://github.com/dogenthq/KorvaTTS) |

Các thư viện JNI, voice-runtime và extension ZIP đã đóng gói được liệt kê cùng SHA-256 trong [bundled-binaries.json](docs/licensing/bundled-binaries.json). Cần xác định chính xác revision, mã nguồn sửa đổi, giấy phép, NOTICE, cách tái tạo binary và quyền phân phối từ người cung cấp chúng. Giấy phép từng model, giọng và dữ liệu huấn luyện phải kiểm tra riêng. Không suy ra giấy phép chỉ từ tên tệp.

## Phụ thuộc khác

Các điểm đối chiếu trực tiếp: [Gradle app](app/build.gradle), [Gradle module kính](miuix-glass-kyant/build.gradle). AndroidX/Compose, Kotlin Coroutines/Serialization, quickjs-kt, OkHttp, Coil, Dexmaker, jsoup, MNN/ncnn, Google Play services/Cronet và các thư viện transitives cần inventory theo **runtime dependency graph thực tế** và license/NOTICE đúng phiên bản. QuickJS có giấy phép MIT; khai báo thư viện cấp cao không thay thế việc rà bản native/gián tiếp. Dữ liệu vBook, script/extension, từ điển và shader nền cũng cần xác nhận provenance nếu lấy từ bên thứ ba.

Xem [checklist phát hành](docs/licensing/RELEASE_CHECKLIST.md) để giải quyết các mục còn mở.
