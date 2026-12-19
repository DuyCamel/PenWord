# Hàng đợi công việc PenWord

Agent điều phối đọc [AGENTS.md](AGENTS.md) trước khi chia việc. Bảng này xếp theo thứ tự ưu tiên trong từng mốc. Khi thiếu thiết bị, tiếp tục các việc độc lập. Chỉ chuyển sang “Đạt” khi có bằng chứng trong [PROGRESS.md](PROGRESS.md).

## 0.1 · Chứng minh chuỗi từ bút đến Word

| ID | Agent phụ trách | Phụ thuộc | Điều kiện hoàn tất | Trạng thái |
|---|---|---|---|---|
| B01 | Build | JDK 17, SDK 35 | Chạy testDebugUnitTest, assembleDebug, lintDebug. Ghi mã thoát, APK và lỗi cần sửa | CI đã chạy test và tạo APK, còn lintDebug |
| B02 | Build | Gradle 8.9 | Tạo Gradle Wrapper từ công cụ chính thức, đối chiếu checksum, kiểm thử trên Windows và CI | Chưa làm |
| D01 | Xuất tệp | B01 | Test DOCX đạt, Word mở được tệp có chữ Việt, dấu &, tab, dòng trống | JUnit đạt, cần thử trên Word |
| I01 | Nhận dạng | B01, máy Android | Tải tiếng Việt, khởi động lại khi tắt mạng, nhận “Tôi đi học”, kiểm tra khi thiếu mô hình | Có mã, chưa chạy |
| C01 | Camera | B01, máy Android | Ghi nét khi giữ, ngắt khi mất dấu, hoạt động lại sau khi thu hồi quyền và mở lại | Có mã, chưa chạy |
| N01 | Giao diện | B01 | Mở lại bản nháp sau khi đóng, kiểm tra lỗi xuất và lỗi nhận dạng không làm mất nội dung | Có mã, chưa chạy |
| Q01 | QA | I01, C01, D01, N01 | Hoàn tất các ca ngoại tuyến, chép 15 phút và công bố số đo theo từng phương thức nhập | Chưa đo |

## 0.2 · Ưu tiên sau khi có bản chạy được

- [ ] **C02** — Tách bộ tìm dấu khỏi ImageProxy. Tạo khung YUV giả để test xoay, stride, hai cụm xanh, mất dấu và chấm nhỏ. Có thể viết test trước B01.
- [ ] **C03** — Đo sai số ở bốn góc và giữa bàn. So sánh trước và sau hiệu chỉnh phối cảnh trên cùng một tập mẫu.
- [ ] **N02** — Thêm mô hình môn, bài, dòng, dữ liệu nét. Viết kiểm thử di chuyển bản nháp hiện tại vào kho mới và khôi phục sau khi dừng đột ngột.
- [ ] **I02** — Hiển thị phương án nhận dạng thay thế và cho sửa riêng từng dòng. Ghi lỗi trước khi sửa trong chế độ kiểm thử có đồng ý.
- [ ] **D02** — Xuất tên môn, tiêu đề, ngày và đoạn văn. Kiểm tra file dài, vị trí lưu hết chỗ và hủy trình chọn tệp.
- [ ] **Q02** — Đo thời gian sửa và số từ đúng mỗi phút so với viết tay trên giấy. Chỉ lấy số liệu do người dùng chủ động cung cấp.

## Nghiên cứu độc lập

- [ ] **R01** — Tạo công cụ ghi mẫu tùy chọn, không gửi dữ liệu mặc định. Xác nhận đồng bộ nhãn chạm bàn.
- [ ] **R02** — Đánh giá giải pháp hình học và mô hình chạm bàn trên các phiên tách biệt. Duy trì chế độ nút giữ làm đối chứng.
- [ ] **R03** — Dùng khung hình đã che ngòi cho đầu vào, giữ dữ liệu ngòi thật riêng để chấm. Đánh giá sai số và CER trước khi tích hợp.
- [ ] **R04** — Chỉ nhập mô hình đã qua thử nghiệm ngoại tuyến và có cách quay về phiên bản cũ. Xem [TRAINING.md](TRAINING.md).
