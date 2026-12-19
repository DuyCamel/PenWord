# Nhật ký PenWord

## Mốc 0.1 · 19/12/2026

**Trạng thái** — Đã viết mã thử nghiệm và cấu hình kiểm thử. Chưa có kết quả build APK hoặc số đo nhận dạng thực tế. Chưa huấn luyện mô hình riêng.

| Phạm vi | Bằng chứng hiện có | Còn thiếu |
|---|---|---|
| Điều phối | Đã phân công agent cho camera, nhận dạng, DOCX, tài liệu, build và Git. Môi trường tạo bản đầu không tìm thấy ECC | Nạp ECC có sẵn khi sang máy chủ dự án và ghi tên skill thật |
| Android | Gradle Kotlin DSL, manifest, workflow Android. Đã kiểm tra cú pháp XML và YAML | JDK phát triển, Gradle và Android SDK để chạy B01 |
| Camera | PenCamera.kt lọc thành phần liên thông màu xanh trên YUV. Kiểm tra số học tọa độ và stride bằng dữ liệu giả | Thiết bị thật, đo độ trễ, hiệu chỉnh góc, phân biệt ngòi và vòng màu |
| Nhận dạng | VietInk.kt và giao diện nhập cảm ứng. Đã rà soát chữ ký SDK | Kiểm tra tải mô hình, chế độ máy bay và CER |
| Bài học | MainActivity.kt lưu một bản nháp văn bản, Docx.kt và DocxTest.kt | Chạy JUnit, thử mở bằng Word, xác minh vòng đời trên máy |

### Tiếp tục từ đây

1. Agent Git kiểm tra repo hiện hành, thay đổi cục bộ và CI gần nhất. Nếu đã có lần build, đọc kết quả trước khi chạy lại.
2. Agent build làm B01. Khi có Gradle chính thức, làm B02. Agent camera có thể chuẩn bị C02 song song. Hạn chế thay đổi giao diện đến khi có kết quả đầu tiên.
3. Sửa lỗi build đến khi đạt. Nếu thiếu điện thoại, hoàn tất phần kiểm thử JVM khả thi rồi gộp các bước cần thiết bị theo TESTING.md.
4. Cập nhật bảng việc theo kết quả thật. Không lấy kết quả kiểm thử cảm ứng làm số liệu cho camera.

### Mẫu ghi mốc tiếp theo

- Ngày, phiên bản hoặc commit, agent, skill ECC và mã việc.
- Tệp thay đổi, quyết định kỹ thuật và lý do.
- Lệnh đã chạy, môi trường, mã thoát, báo cáo, thông số đo được.
- Phần còn chặn, cách đã thử, hành động tiếp theo có thể làm ngay.
