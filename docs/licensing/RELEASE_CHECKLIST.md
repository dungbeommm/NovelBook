# Checklist giấy phép trước khi phát hành NovelBook

## Việc đã xác định / chuẩn bị
- [x] Xác định Melox GPL-3.0 từ thông báo trong source và revision của phần đã port.
- [x] Chủ quyền dự án xác nhận cấp phép GPL-3.0-only cho mã NovelBook; đã thêm LICENSE gốc.
- [x] Chuẩn bị đính kèm toàn văn GPL-3.0 và ghi công Melox trong assets; giữ các giấy phép Apache/OFL hiện có.
- [x] Chuẩn bị link mã nguồn theo đúng repository và SHA build CI trong Giới thiệu.
- [x] Lập inventory SHA-256 cho thư viện native, voice-runtime và extension đóng sẵn.
- [x] Source app #116: https://github.com/dungbeommm/NovelBook/tree/d5308acdb0c09fc3f9189d0e7ed774a608e947e9
- [ ] Chưa build APK chứa thay đổi tài liệu, chưa xác nhận tích hợp runtime.

## Điều kiện còn thiếu (không được tuyên bố đã tuân thủ đầy đủ)
1. Giấy phép mã NovelBook đã chọn GPL-3.0-only theo xác nhận của người có quyền cấp phép. Không đổi các giấy phép của bên thứ ba. Xác minh khả năng tương thích của các sản phẩm phân phối (bao gồm dependency gián tiếp).
2. Cung cấp Corresponding Source theo GPL-3.0 đối với toàn bộ phần tác phẩm kết hợp chịu GPL khi phân phối: nguồn chỉnh sửa, script build/cài đặt và các dependency cần thiết theo định nghĩa của GPL. Không giả định repo công khai là đủ nếu runtime còn là binary không có nguồn/revision. Không yêu cầu công khai mật khẩu, bí mật đăng nhập hay khóa ký riêng.
3. Xác minh nguồn/giấy phép của mỗi binary trong [inventory](bundled-binaries.json), đặc biệt libpipertts.so, engine-1..4.jar và libaudiocpp.so. Người duy trì xác nhận tự biên dịch từ source upstream. Tên dự án trong Ghi công chưa chứng minh revision và cấu hình build tương ứng. Nếu không có quyền/nguồn cần thiết, thay bằng bản có provenance/giấy phép phù hợp trước khi phân phối.
4. Lấy dependency graph debug/release bằng Gradle, xuất SBOM/license/NOTICE đúng phiên bản (gồm JNI phụ thuộc, dữ liệu, fonts và giải pháp cho các điều khoản không tương thích). Kiểm tra Google SDK theo điều khoản phân phối tương ứng, không tự giả định tương thích với GPL.
5. Đối chiếu từng model và catalog theo license riêng; lưu nguồn/copyright/quyền phân phối cho extension, shader và từ điển đóng kèm. Không lấy giấy phép engine áp cho trọng số model.
6. Bổ sung license và attribution cần thiết vào **APK** và repo trước phát hành. Xác minh APK cuối cùng thật sự chứa các file notice; không dựa vào META-INF đã bị Gradle loại trừ.
7. Với mỗi APK phát hành, lưu mapping package + versionCode + SHA-256 APK -> commit chính xác + source/NOTICE tương ứng. Giữ source tương ứng với từng APK còn được phân phối; không chỉ trỏ rolling tag debug-latest vì tag hoặc nội dung có thể lệch bản APK. Nếu phần build bên ngoài còn thiếu, đính kèm nguồn/build script hợp lệ sau khi xác minh. Không công bố APK mới khi chưa đạt các điều kiện trên.

Tham khảo: [GPLv3](https://www.gnu.org/licenses/gpl-3.0.en.html), [GitHub licensing documentation](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/licensing-a-repository).
