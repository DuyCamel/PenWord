# Kiểm tra nhận dạng ngoại tuyến bằng nét cảm ứng

Chỉ chạy trên máy ảo Android dành riêng cho QA, dùng bản debug và dữ liệu giả.
Ứng dụng sẽ tự lưu nét thử vào bài. Mặc định công cụ dừng khi có đề xuất đầu tiên.

1. Cài bản debug dùng khóa debug mặc định của Android. Tải mô hình tiếng Việt
   trong PenWord rồi bật chế độ máy bay và tắt Wi-Fi. Mở lại ứng dụng.
2. Tạo bài mới với tiêu đề `A02`, để trống môn học, giữ ngày mặc định, không
   nhập văn bản hoặc nét. Đóng bàn phím. Chờ thông báo sẵn sàng ngoại tuyến.
3. Trên Windows đặt `JAVA_HOME` trỏ đến JDK 17, `ANDROID_HOME` trỏ đến SDK có
   platform 35, build-tools 34.0.0 và platform-tools. Chạy từ gốc dự án,
   thay mã máy ảo bằng thiết bị QA lấy từ `adb devices`.

```powershell
.\qa\inkprobe\Build-Probe.ps1
.\qa\inkprobe\Invoke-Probe.ps1 -Serial emulator-5554
```

Helper gửi 15 nét cảm ứng tổng hợp rồi bấm **Chốt dòng**. Đối chiếu giá trị
`candidate` với câu chuẩn “Tôi đi học” trước khi sửa. Mã thành công chỉ xác
nhận đã đọc được đề xuất đầu tiên. Dữ liệu đầu vào chỉ có tọa độ và thời gian.
Phép thử đơn lẻ này không đại diện chữ viết người thật hoặc kết quả camera.
Sau khi chạy, script gỡ riêng helper vừa cài. Muốn chạy lại hãy tạo bài
`A02` mới với vùng viết trống.

Thêm `-VerifyReview` vào lệnh thứ hai để kiểm tra I02 trên bài trống vừa tạo.
Sau khi ghi nhận đề xuất đầu tiên, kịch bản đánh dấu đồng ý lưu đề xuất đo,
chốt văn bản giả `A02 QA`, đổi thành `A02 đã sửa` và kiểm tra lịch sử.
Sau đó kịch bản xác nhận xóa **đề xuất đo của dòng thử** và kiểm tra lại
văn bản cùng vùng nét. Việc này cũng xóa lịch sử hoàn tác của ứng dụng.
Chỉ chạy tùy chọn này trên máy ảo QA không chứa dữ liệu người dùng.
Kết quả I02 thành công có thêm dòng `review=opt_in_edit_erase_ok`.
