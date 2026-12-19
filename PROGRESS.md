# Nhật ký PenWord

## Mốc 0.1 · 19/12/2026

**Trạng thái** — Đã viết mã thử nghiệm và cấu hình kiểm thử. [GitHub Actions #3](https://github.com/DuyCamel/PenWord/actions/runs/50498213120) đã chạy thành công testDebugUnitTest và assembleDebug trên mã 971a682. Chưa có số đo nhận dạng thực tế. Chưa huấn luyện mô hình riêng.

| Phạm vi | Bằng chứng hiện có | Còn thiếu |
|---|---|---|
| Điều phối | Đã phân công agent cho camera, nhận dạng, DOCX, tài liệu, build và Git. Môi trường tạo bản đầu không tìm thấy ECC | Nạp ECC có sẵn khi sang máy chủ dự án và ghi tên skill thật |
| Android | Gradle Kotlin DSL, manifest, workflow Android. Đã kiểm tra cú pháp XML và YAML | lintDebug và kiểm tra trên máy thật |
| Camera | PenCamera.kt lọc thành phần liên thông màu xanh trên YUV. Kiểm tra số học tọa độ và stride bằng dữ liệu giả | Thiết bị thật, đo độ trễ, hiệu chỉnh góc, phân biệt ngòi và vòng màu |
| Nhận dạng | VietInk.kt và giao diện nhập cảm ứng. Đã rà soát chữ ký SDK | Kiểm tra tải mô hình, chế độ máy bay và CER |
| Bài học | MainActivity.kt lưu một bản nháp văn bản, Docx.kt và DocxTest.kt | Thử mở bằng Word, xác minh vòng đời trên máy |

### Biên bản kiểm tra trên GitHub Actions

Hai lần đầu dừng tại bước chuẩn bị SDK. Lần thứ ba gọi sdkmanager theo đường dẫn đầy đủ của SDK trên runner. Lệnh `gradle --no-daemon testDebugUnitTest assembleDebug` thành công trong 1 phút 29 giây. Bộ test gồm ba ca JUnit cho DOCX. Artifact PenWord-debug dung lượng 18.542.057 byte là ZIP chứa APK debug. Mỗi lần build có thể tạo kích thước khác. Xem lần chạy gần nhất nếu artifact đã hết hạn.

### Tiếp tục từ đây

1. Agent Git kiểm tra repo hiện hành, thay đổi cục bộ và CI gần nhất. Nếu đã có lần build, đọc kết quả trước khi chạy lại.
2. Agent build chạy phần lint còn thiếu của B01. Khi có Gradle chính thức, làm B02. Agent camera có thể chuẩn bị C02 song song. Hạn chế thay đổi giao diện đến khi có kết quả đầu tiên.
3. Sửa lỗi build đến khi đạt. Nếu thiếu điện thoại, hoàn tất phần kiểm thử JVM khả thi rồi gộp các bước cần thiết bị theo TESTING.md.
4. Cập nhật bảng việc theo kết quả thật. Không lấy kết quả kiểm thử cảm ứng làm số liệu cho camera.

### Mẫu ghi mốc tiếp theo

- Ngày, phiên bản hoặc commit, agent, skill ECC và mã việc.
- Tệp thay đổi, quyết định kỹ thuật và lý do.
- Lệnh đã chạy, môi trường, mã thoát, báo cáo, thông số đo được.
- Phần còn chặn, cách đã thử, hành động tiếp theo có thể làm ngay.
