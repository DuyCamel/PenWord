# PenWord · Kiểm thử và nghiệm thu

Các ngưỡng trong tài liệu là mục tiêu. Ghi kết quả đo thực tế vào [PROGRESS.md](PROGRESS.md), kèm thiết bị, phiên bản mã, lỗi còn mở và các bước chưa chạy. Mỗi ca có một trạng thái **đạt**, **lỗi**, **chưa triển khai** hoặc **chưa chạy**.

## 1. Kiểm tra bản dựng

Dùng JDK 17, Android SDK 35 và Build Tools 34.0.0. Từ thư mục gốc, chạy Gradle Wrapper 8.9 trên PowerShell như sau.

```powershell
.\gradlew.bat --no-daemon testDebugUnitTest assembleDebug
.\gradlew.bat --no-daemon lintDebug
```

Trên Linux và macOS thay `.\gradlew.bat` bằng `sh ./gradlew`. Lần chạy đầu cần mạng để tải Gradle và các phụ thuộc.

- Xem báo cáo tại `app/build/reports/tests/testDebugUnitTest/index.html` và `app/build/reports/lint-results-debug.html`.
- Kiểm tra `app/build/outputs/apk/debug/app-debug.apk`. Cài trên thiết bị thử Android 8.0 trở lên bằng Android Studio hoặc dùng `adb install -r app/build/outputs/apk/debug/app-debug.apk` khi đã kết nối đúng máy thử.
- Kiểm tra DOCX trên JVM gồm cấu trúc ZIP, liên kết tài liệu chính, chữ Việt, emoji, dòng trống, tab và ký tự không hợp lệ. Mở tệp bằng Word là một phép thử tương thích riêng.
- Khi máy thiếu SDK hoặc không tải được phụ thuộc, ghi đúng bước dừng. Không đánh dấu APK đã chạy chỉ vì có cấu hình build hoặc workflow.

Kiểm tra [công cụ đo ngoại tuyến](tools/README.md) bằng Python 3.10 trở lên và Node.js 18 trở lên.

```sh
python -m unittest discover -s tools -p "test_*.py"
node --check tools/recorder.js
```

## 2. Kiểm tra nhanh trên điện thoại

| Mã | Thao tác | Kết quả mong đợi |
|---|---|---|
| A01 | Mở ứng dụng mới cài khi chưa có mạng và chưa tải mô hình | Nêu rõ thiếu mô hình, không treo, có thể nhập tay |
| A02 | Kết nối mạng, tải tiếng Việt, đóng ứng dụng, bật chế độ máy bay rồi mở lại | Nhận dạng được dòng mới khi offline |
| A03 | Từ chối camera, viết “Tôi đi học” trên màn hình | Vẫn tạo và nhận dạng nét cảm ứng |
| A04 | Mở camera, đặt một vòng xanh lam duy nhất gần ngòi, vẽ L và vòng tròn | Đúng chiều, không lật, không kéo méo rõ rệt |
| A05 | Giữ và thả nút theo từng nét khi viết “i”, “t”, “đ”, “ộ” | Không kéo đường thừa, không xóa dấu nhỏ |
| A06 | Che vòng màu một giây, di chuyển rồi để lộ lại | Không nối tắt hai vị trí qua khoảng mất bám |
| A07 | Đặt thêm vật xanh lam trong khung hình | Ghi nhận nếu hệ thống bám nhầm. Thử lại khi bỏ vật gây nhiễu |
| A08 | Đổi chế độ hoặc chuyển ứng dụng khi đang giữ nút, rồi quay về | Không tự vẽ tiếp nét cũ, camera có thể hoạt động lại |
| A09 | Bắt đầu nhận dạng rồi thêm dấu, sửa chữ hoặc xóa nháp trước khi có kết quả | Kết quả cũ không ghi đè thay đổi mới |
| A10 | Lưu ba dòng, đóng cưỡng bức sau khi xác nhận đã lưu và mở lại | Nội dung đúng, không trùng dòng và không đảo thứ tự |
| A11 | Hủy chọn nơi lưu DOCX, sau đó thử xuất lại | Không báo thành công giả, bài gốc còn nguyên |
| A12 | Xuất DOCX có dòng trống và “Cơ sở dữ liệu <A & B> 📚” | Word mở không yêu cầu sửa, văn bản chỉnh sửa được và giữ nguyên dấu |
| A13 | Bật chế độ máy bay, chép bài 15 phút rồi lưu và xuất | Không mất dòng đã chốt, không cần máy chủ, ghi lại nhiệt và pin |

### Kiểm tra cảm ứng bằng nét tổng hợp

Với A02 và I02, xem [hướng dẫn chạy trên AVD riêng](qa/inkprobe/README.md). Kịch bản gửi tọa độ và thời gian vào vùng viết. So sánh đề xuất đầu với câu chuẩn trước mọi thao tác sửa. Tùy chọn kiểm tra I02 chỉ dùng trên bài giả vì có bước xóa đề xuất đo và lịch sử hoàn tác.

### Lặp lại phần cảm ứng của A13 trên máy ảo

Dùng riêng một AVD trống dành cho kiểm thử, không có dữ liệu cá nhân. Đã thử với Google APIs 35 x86_64 ở chế độ dọc. Thêm `platform-tools` vào PATH, dùng Python 3.10 trở lên và thay mã máy ảo trong lệnh bằng mã từ `adb devices`. Không chạy trên điện thoại thật.

1. Cài APK, tải mô hình tiếng Việt rồi bật chế độ máy bay và tắt Wi-Fi trong AVD. Mở lại và chờ báo sẵn sàng.
2. Tạo bài mới có tên chính xác **A13**, để môn trống, giữ ngày mặc định. Để trống văn bản và vùng nét, chọn chế độ cảm ứng rồi đóng bàn phím. Không tương tác với AVD trong lúc chạy.
3. Chạy `python qa/offline_ink.py --serial emulator-5584`. Mặc định 900 giây. Có thể dùng `--seconds 30` cho lần chạy nhanh với một bài mới riêng.
4. Kịch bản vẽ một nét dọc và chấm, duyệt đề xuất đầu, kiểm tra văn bản và lấy PSS sau mỗi dòng. Cứ mười dòng và khi kết thúc, kịch bản buộc dừng ứng dụng, mở lại rồi so toàn văn. Các dòng đã chốt được giữ lại.
5. Xuất bài qua trình chọn tệp với tên mới. So số dòng nội dung và thứ tự với bài sau khôi phục, tách riêng tiêu đề và ngày. Kiểm tra bằng Word. Kết quả AVD chỉ cho thấy độ ổn định của luồng cảm ứng với nét giả. Pin, nhiệt độ, tốc độ viết và chất lượng nhận dạng phải đo trên thiết bị thật.

## 3. Đánh giá nhận dạng có đối chứng

Xem [bộ 30 câu và cách ghi phép đo](qa/MEASUREMENT.md). Dùng các câu chưa xuất hiện trong quá trình tinh chỉnh, mỗi câu có ít nhất một từ mang dấu. Ghi bản chuẩn trước khi viết. Thêm số, tên môn và các cặp dễ nhầm như “ma, mà, má, mả, mã, mạ”. Dùng cùng nội dung cho các chế độ sau và đảo thứ tự thử giữa các phiên.

1. **Cảm ứng** đo khả năng nhận dạng khi có sẵn nét và sự kiện nhấc bút.
2. **Thấy vòng gần ngòi, tiếp xúc thủ công** đo thêm ảnh hưởng của camera và thao tác giữ nút.
3. **Tiếp xúc tự động** chỉ thử khi đã có bộ dự đoán. Dùng lại cùng chuỗi quan sát và so với nhãn đối chứng.
4. **Chỉ thấy phần thân trên như clip** dùng bản ghi có góc nhìn đối chứng. Che cả mặt giấy, ngòi và vòng màu gần ngòi trước khi xử lý. Chặn mọi khung cuối có người giơ đáp án. Không cấp sẵn câu cần đoán cho bộ nhận dạng. Thêm một lượt xoay bút quanh ngòi cố định và một lượt di chuyển trên không. Ghi riêng trường hợp hệ thống không đưa ra kết quả.

Nếu chế độ 2 kém hơn chế độ 1, xem lại đường nét trước khi thay mô hình tiếng Việt. Nếu không có dữ liệu ở chế độ 4, ghi rõ mức hỗ trợ hiện tại chỉ là theo dõi vòng màu.

### Chỉ số

| Chỉ số | Phương pháp | Mục tiêu đề xuất |
|---|---|---|
| Độ trễ hiển thị | Từ chụp đến khung hình hiển thị trên cùng cơ sở đồng hồ, hoặc quay tốc độ cao cả bút và màn hình. Lấy phân vị 95 | Dưới 100 ms |
| Sai số ký tự CER | Tổng khoảng cách Levenshtein của từng cặp câu chia tổng số ký tự chuẩn. Chuẩn hóa NFC, giữ dấu, đo trước khi sửa | Tối đa 10% khi thấy gần ngòi |
| Chạm và nhấc tự động | Ghép một đối một theo loại sự kiện trong ±50 ms. Tính F1 riêng cho chạm và nhấc | Mỗi loại từ 0,90 |
| Sai số vị trí | Khoảng cách giữa ngòi dự đoán và ngòi chuẩn trên mặt bàn khi chạm | Ghi trung vị và phân vị 95 theo mm |
| Tốc độ sử dụng | Số từ đúng sau sửa chia thời gian gồm cả lúc sửa và chốt | So với tốc độ chép bằng giấy của cùng người |

Với F1, dùng `2 × TP / (2 × TP + FP + FN)`. TP là số sự kiện ghép được, FP là số phát hiện thừa, FN là số bị bỏ sót. Nếu không có sự kiện để đo, đánh dấu thiếu dữ liệu. Với CER, tính cả các câu không nhận được chữ nào dưới dạng chuỗi rỗng.

## 4. Mẫu ghi kết quả

```text
Ngày / phiên bản mã / người kiểm tra:
Thiết bị / Android / hướng camera / điều kiện ánh sáng:
Chế độ / số câu / thời lượng / FPS thực:
Ca đã chạy / lỗi tái hiện / ca bị chặn:
CER trước sửa / số từ đúng mỗi phút sau sửa:
Độ trễ p95 / F1 chạm / F1 nhấc:
Dung lượng sau tải mô hình / RAM đỉnh / hao pin:
Tệp DOCX mở bằng / kết quả so với bài lưu:
Bước khắc phục và phép thử lại:
```

Không đưa nội dung bài học riêng tư, ảnh lớp học, nhật ký chứa định danh thiết bị hoặc video cá nhân lên hệ thống CI hoặc GitHub. Dùng đoạn văn giả lập khi cần tái hiện lỗi công khai.
