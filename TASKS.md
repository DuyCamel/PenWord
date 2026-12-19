# Hàng đợi công việc PenWord

Agent điều phối đọc [AGENTS.md](AGENTS.md) trước khi chia việc. Bảng này xếp theo thứ tự ưu tiên trong từng mốc. Khi thiếu thiết bị, tiếp tục các việc độc lập. Chỉ chuyển sang “Đạt” khi có bằng chứng trong [PROGRESS.md](PROGRESS.md).

## 0.1 · Chứng minh chuỗi từ bút đến Word

| ID | Agent phụ trách | Phụ thuộc | Điều kiện hoàn tất | Trạng thái |
|---|---|---|---|---|
| B01 | Build | JDK 17, SDK 35 | Chạy testDebugUnitTest, assembleDebug, lintDebug. Ghi mã thoát, APK và lỗi cần sửa | Đạt trên Windows. Còn cảnh báo phụ thuộc và khóa màn hình dọc |
| B02 | Build | Gradle 8.9 | Tạo Gradle Wrapper từ công cụ chính thức, đối chiếu checksum, kiểm thử trên Windows và CI | Đạt trên Windows và [CI #4](https://github.com/DuyCamel/PenWord/actions/runs/50502194893). Khớp SHA-256 của ZIP và JAR |
| D01 | Xuất tệp | B01 | Test DOCX đạt, Word mở được tệp có chữ Việt, dấu &, tab, dòng trống | Đạt trên JVM và Word 16.0 |
| I01 | Nhận dạng | B01, máy Android | Tải tiếng Việt, khởi động lại khi tắt mạng, nhận “Tôi đi học”, kiểm tra khi thiếu mô hình | Đạt trên AVD với 15 nét giả. Chưa xác minh chữ viết tay trên điện thoại thật |
| C01 | Camera | B01, máy Android | Ghi nét khi giữ, ngắt khi mất dấu, hoạt động lại sau khi thu hồi quyền và mở lại | Cấp, thu hồi, cấp lại và mở lại camera đã thử trên AVD. Cần vòng xanh và camera thật |
| N01 | Giao diện | B01 | Mở lại bản nháp sau khi đóng, kiểm tra lỗi xuất và lỗi nhận dạng không làm mất nội dung | Đã thử khôi phục, thiếu mô hình và hủy xuất trên AVD. Hết dung lượng mới mô phỏng trên JVM |
| Q01 | QA | I01, C01, D01, N01 | Hoàn tất các ca ngoại tuyến, chép 15 phút và công bố số đo theo từng phương thức nhập | Qua 908,2 giây với 160 dòng cảm ứng giả trên AVD. Cần buổi viết và đo trên máy thật |

## 0.2 · Ưu tiên sau khi có bản chạy được

- [x] **C02** — Tách bộ tìm dấu khỏi ImageProxy. Năm ca JVM kiểm tra YUV giả gồm xoay, stride, hai cụm xanh, mất dấu và chấm nhỏ.
- [ ] **C03** — Đã có hiệu chỉnh phối cảnh và kiểm thử hình học. Cần đo bốn góc và giữa bàn trước và sau hiệu chỉnh trên cùng tập mẫu thật.
- [x] **N02** — Môn, bài, dòng, nét và di chuyển bản nháp đã qua JVM và khôi phục sau khi dừng đột ngột trên AVD.
- [x] **I02** — AVD đã chọn được ứng viên thay thế, sửa từng dòng, đồng ý ghi đề xuất đầu tiên và xóa đề xuất đo trong giao diện.
- [x] **D02** — Đã thử môn, tiêu đề, ngày và 3.000 dòng trên Word, hết chỗ bằng luồng ghi giả trên JVM, hủy và xuất lại trên AVD.
- [ ] **Q02** — Đã có [công cụ](tools/README.md). Cần thời gian sửa và số từ đúng mỗi phút so với giấy do người dùng chủ động cung cấp.

## Nghiên cứu độc lập

- [ ] **R01** — Đã có [trình ghi nhãn cục bộ](tools/recorder.html) và kiểm tra đồng bộ trên mẫu giả. Cần xác nhận với video và nhãn chạm bàn có đồng ý.
- [ ] **R02** — Có quy tắc tốc độ và hồi quy logistic trên máy tính. Cần so sánh trên các phiên thật tách biệt và duy trì nút giữ làm đối chứng.
- [ ] **R03** — Đã tách đầu vào quan sát và nhãn đối chứng trong công cụ chấm. Cần khung hình đã che ngòi, vị trí ngòi thật riêng để chấm và đánh giá sai số cùng CER trước khi tích hợp.
- [ ] **R04** — Chỉ nhập mô hình đã qua thử nghiệm ngoại tuyến và có cách quay về phiên bản cũ. Xem [TRAINING.md](TRAINING.md).
