# Nhật ký PenWord

## 19/12/2026 · Tiếp tục từ ce859fa trên Windows

- Đã đọc các skill ECC 2.2.3 `agentic-engineering`, `parallel-execution-optimizer` và `verification-loop` để chia việc và kiểm chứng. Agent tích hợp phụ trách B01, B02 và nhật ký. Agent camera phụ trách C02, C03. Agent ứng dụng phụ trách N01, N02, I02 và D02.
- `git status -sb` và `gh run list --limit 3` trả mã 0. Nhánh main ban đầu cùng mốc origin/main. Giữ nguyên các thay đổi có trước ở AGENTS.md và SKILL.md. Lần chạy mới nhất là #3 trên 971a682. Workflow mới gọi wrapper và thêm lint, chưa được CI kiểm chứng.
- B02 đã tạo Gradle Wrapper từ bản phân phối 8.9 chính thức bằng tác vụ `wrapper --gradle-version 8.9 --distribution-type bin --gradle-distribution-sha256-sum …`. `Get-FileHash` khớp SHA-256 do Gradle công bố cho [ZIP](https://services.gradle.org/distributions/gradle-8.9-bin.zip.sha256) và [JAR](https://services.gradle.org/distributions/gradle-8.9-wrapper.jar.sha256). Tạo wrapper và `.\gradlew.bat --version` đều trả mã 0 trên Windows.
- B01 dùng Temurin 17, Android SDK 35 và Build Tools 34.0.0 trong thư mục tạm, đã kiểm tra checksum. `adb devices` trả mã 0, danh sách trống. Chưa chạy A01–A13 trên điện thoại.
- D01 trên mã ban đầu dùng `Docx.write` tạo tài liệu giả và mở qua Word 16.0 COM ẩn. Nội dung khớp chữ Việt, `<A & B>`, emoji, dòng trống, tab và khoảng trắng. Sửa thử rồi đóng không lưu, mã 0, `format=12 paragraphs=5 matches=True editable=True tabs=1`. Phép thử này không đi qua trình chọn tệp Android.

### Bản dựng và dữ liệu giả

- B01 trên Windows 11 chạy `.\gradlew.bat --no-daemon lintDebug` trả 0 với 12 cảnh báo ban đầu. Bản tích hợp đầu tiên trùng lớp Pad và còn gọi API VietInk cũ trong lúc tách giao diện, mã 1. Sau khi cập nhật MainActivity, `.\gradlew.bat --no-daemon testDebugUnitTest assembleDebug lintDebug` trả 0 với 17 ca và APK 35.599.070 byte. Lần chạy sau khi thêm C03 có 20 ca đạt. Đã thêm biểu tượng, khai báo ngăn sao lưu và chuyển nhãn sang tài nguyên. Còn 6 cảnh báo phiên bản phụ thuộc và 2 cảnh báo màn hình dọc. Giữ nguyên phiên bản thư viện và hướng hiển thị cho tới khi kiểm tra xoay máy giữa nét.
- C02 có 5 ca JVM trên mặt phẳng màu YUV giả và C03 có 2 ca JVM kiểm tra chiếu bốn góc, một điểm trong và đầu vào không hợp lệ. Chưa có góc máy hay mẫu thử thật để đo sai số.
- D02 kiểm thử luồng ghi hết dung lượng ngay đầu, giữa và gần cuối ZIP. Word 16.0 mở tệp giả 9.667 byte, 3.003 đoạn bao gồm tiêu đề, môn, ngày và 3.000 dòng Unicode. Toàn văn khớp, chỉnh sửa được trong bộ nhớ, đóng không lưu, mã 0.
- N02 kiểm thử riêng trên JVM lưu và đọc lại 54.000 điểm giả thuộc 150 dòng, 15 nét mỗi dòng, 24 điểm mỗi nét. Kích thước tệp mẫu 884.067 byte. Dữ liệu lỗi không được ghi đè bằng bản rỗng.
- Kiểm tra qua Git Bash trên Windows. Lần đầu biên dịch bài kiểm thử mới cho xóa đề xuất đo trước khi mã hoàn tất, trả 1 do thiếu `hasMeasurement` và `eraseMeasurements`. Sau khi bổ sung, `sh ./gradlew --offline --no-daemon testDebugUnitTest assembleDebug lintDebug` trả 0 trong 53 giây. 28/28 ca JVM đạt, gồm 5 BlueMarker, 2 DeskCalibration, 5 Docx, 16 Notebook. Lint có 0 lỗi và 8 cảnh báo. APK `app/build/outputs/apk/debug/app-debug.apk` 36.004.633 byte, SHA-256 `B82BAF189874CAA65CAB4883F214B441F389A9AE17503F051B1A326D47792860`. Xem `app/build/reports/tests/testDebugUnitTest/index.html` và `app/build/reports/lint-results-debug.html`.
- `python -m unittest discover -s tools -p 'test_*.py'` đạt 15/15 và `node --check tools/recorder.js` trả 0 trên Windows. Các kiểm tra chỉ dùng dữ liệu giả. Hướng dẫn ghi mẫu và đánh giá trong [tools/README.md](tools/README.md).

### Kiểm tra AVD Android 15

Android Emulator 37.3.10 chạy Google APIs 35 x86_64, WHPX, 1080 × 2240, 420 dpi, hướng dọc, không kết nối camera thật. Chỉ dùng dữ liệu giả trong thư mục tạm. Các kết quả dưới đây thu được qua nhiều bản debug trong phiên, không dùng để công bố độ chính xác của camera hay nhận dạng chữ viết tay.

- A01, A03, A10. Dựng riêng mã ce859fa, cài bằng ADB, nhập ba dòng, buộc dừng rồi cập nhật bằng `adb install -r` trong chế độ máy bay. Ba dòng xuất hiện đúng thứ tự và ứng dụng báo cần tải mô hình. Từ chối quyền camera, dùng cảm ứng giả viết một nét dọc và một chấm. Chốt khi thiếu mô hình không làm mất bài. Sau `am force-stop` và mở lại, kiểm tra cả hai vị trí trên ảnh màn hình AVD có màu nét và một điểm ngoài nét có màu nền.
- A02, A09, I02. Tải mô hình tiếng Việt trên AVD, `du -h` báo khoảng 22 MiB cho thư mục mô hình. Bật chế độ máy bay, xác nhận Wi-Fi tắt và mở lại sau khi buộc dừng. Chốt rồi thêm ngay một chấm khiến ứng dụng từ chối kết quả cũ và giữ nét. Bỏ chấm vừa thêm, chốt lại, kiểm tra đề xuất đầu là “i”, chọn “I” rồi xác nhận thành dòng thứ tư.
- A11. Hủy trình chọn tệp hiển thị thông báo hủy và giữ nguyên bài. Thử lại, lưu thành công DOCX 977 byte trong Downloads của AVD.
- A10 phát hiện lỗi đọc kho khi thêm nguồn nét cho dòng gộp. Ứng dụng giữ nguyên tệp 734 byte. Đã tách phiên bản định dạng v2, bổ sung đọc v1 và kiểm tra lại trên cùng AVD. Bản APK có SHA-256 bắt đầu bằng `EE88F779` mở được cả bốn dòng, tạo thêm bài và lưu v2. Kiểm thử JVM đọc mẫu v1 và lưu lại v2 giữ nét của dòng thứ tư.
- A13 bắt đầu 21:55:52 giờ Việt Nam bằng `python qa/offline_ink.py --serial emulator-5584` trên APK `EE88F779`. Dữ liệu cảm ứng giả, không đo pin hay nhiệt trên AVD.

## Lịch sử mốc 0.1 · 19/12/2026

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

### Kế hoạch ghi tại mốc 0.1

1. Agent Git kiểm tra repo hiện hành, thay đổi cục bộ và CI gần nhất. Nếu đã có lần build, đọc kết quả trước khi chạy lại.
2. Agent build chạy phần lint còn thiếu của B01. Khi có Gradle chính thức, làm B02. Agent camera có thể chuẩn bị C02 song song. Hạn chế thay đổi giao diện đến khi có kết quả đầu tiên.
3. Sửa lỗi build đến khi đạt. Nếu thiếu điện thoại, hoàn tất phần kiểm thử JVM khả thi rồi gộp các bước cần thiết bị theo TESTING.md.
4. Cập nhật bảng việc theo kết quả thật. Không lấy kết quả kiểm thử cảm ứng làm số liệu cho camera.

### Mẫu ghi mốc tiếp theo

- Ngày, phiên bản hoặc commit, agent, skill ECC và mã việc.
- Tệp thay đổi, quyết định kỹ thuật và lý do.
- Lệnh đã chạy, môi trường, mã thoát, báo cáo, thông số đo được.
- Phần còn chặn, cách đã thử, hành động tiếp theo có thể làm ngay.
