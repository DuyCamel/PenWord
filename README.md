# PenWord

Ứng dụng Android thử nghiệm cho người muốn chép bài trên mặt bàn bằng bút không mực rồi lưu văn bản tiếng Việt vào Word.

**Bản thử nghiệm** hỗ trợ viết cảm ứng, theo dõi vòng xanh bằng camera sau, nhận dạng từng dòng tiếng Việt, lưu nhiều bài trên máy và xuất DOCX. Đã kiểm tra một số luồng trên máy Android ảo và mở tài liệu mẫu bằng Word. Chưa đo độ chính xác trên điện thoại thật. Xem [nhật ký kiểm chứng](PROGRESS.md) trước khi dùng. Tính năng tự nhận ra lúc nhấc bút và suy ngược chữ khi chỉ thấy đuôi bút vẫn đang nghiên cứu.

## Dùng thử sau khi build

1. Mở ứng dụng, chọn **Tải tiếng Việt** khi có mạng. Sau thông báo sẵn sàng, bật chế độ máy bay, mở lại và kiểm tra.
2. Chạm tên bài ở đầu màn hình để **Tạo bài mới**. Điền môn, tên bài và ngày. **Thư viện bài học** mở lại bài cũ. Lần đầu nâng cấp từ 0.1, ứng dụng đọc bản nháp cũ.
3. Viết “Tôi đi học” vào vùng trắng bằng tay. Chọn **Chốt dòng**, chọn một đề xuất hoặc sửa lại rồi xác nhận. Nút **Giữ nét** cho phép viết thêm. Chỉ chọn **Đo thử dòng này** nếu bạn muốn lưu thêm đề xuất đầu tiên trước khi sửa trên máy.
4. Để sửa, gõ trực tiếp trong ô bài học hoặc đặt con trỏ ở dòng cần sửa, chạm tên bài và chọn **Xem nét và sửa dòng tại con trỏ**. Nếu đã bật đo, có thể chọn **Xóa đề xuất đo** tại đây. Thao tác này giữ văn bản và nét, đồng thời xóa lịch sử hoàn tác. Đóng bàn phím để trở lại vùng viết.
5. Để thử camera, chốt dòng hoặc bỏ hết nét. Gắn một vòng xanh lam sát ngòi bút đầu nhựa. Đặt máy cố định nhìn xuống bàn, tránh vật xanh khác. Bật camera và cấp quyền khi được hỏi. Có thể chọn **Căn mặt bàn** trong menu, nhập kích thước thật theo mm và ghi lần lượt bốn góc theo hướng dẫn. Cần căn lại sau khi mở phiên camera mới.
6. Dùng tay còn lại **giữ nút khi ngòi chạm bàn**, thả khi nhấc. Quan sát nét ở ô bên cạnh. Dùng **Bỏ nét cuối** nếu cần. Ứng dụng đo vị trí vòng màu, chưa suy ra vị trí ngòi bị che.
7. Chờ thông báo đã lưu trước khi đóng. Nếu lưu lỗi, mở menu và chọn **Lưu lại bản nháp**. Chọn **Xuất Word** để lưu môn, tiêu đề, ngày và văn bản đã chốt vào thư mục cục bộ. Mở tệp bằng Word để kiểm tra. Tệp DOCX không chứa các nét viết tay.

## Dựng ứng dụng

Mở thư mục có `settings.gradle.kts`. Cần JDK 17, Android SDK Platform 35 và Build Tools 34.0.0. Đặt `JAVA_HOME` và `ANDROID_HOME` trỏ tới JDK và SDK. Gradle Wrapper tải Gradle 8.9 và kiểm tra SHA-256. Lần build đầu cần mạng để tải các phụ thuộc.

Trên Windows mở PowerShell và chạy

```powershell
.\gradlew.bat --no-daemon testDebugUnitTest assembleDebug lintDebug
```

Trên Linux hoặc macOS chạy

```sh
sh ./gradlew --no-daemon testDebugUnitTest assembleDebug lintDebug
```

APK dự kiến nằm tại `app/build/outputs/apk/debug/app-debug.apk`. Workflow Android trong GitHub Actions cũng chạy lệnh trên khi push hoặc mở pull request. Nếu thành công, tải artifact **PenWord-debug** trong lần chạy tương ứng. Bản debug phục vụ kiểm thử.

Khi nâng cấp trên máy đã có bài học, hãy dùng APK ký bằng cùng khóa. Khóa debug do GitHub Actions tạo có thể khác giữa các lần dựng và khác khóa trên máy cá nhân. Gỡ ứng dụng sẽ xóa cả kho bài và nét viết cục bộ. Hãy xuất bài trước khi đổi bản và dùng máy thử riêng nếu Android báo chữ ký không khớp.

## Hướng dẫn cho Codex

Mở repo trong VS Code ở máy có ECC và agent con. Có thể giao một lần bằng câu sau.

> Đọc AGENTS.md, dùng ECC đã cài để chia việc. Giao mọi lệnh cho agent thực thi, tiếp tục từ PROGRESS.md và TASKS.md đến khi hoàn thành các mục khả thi của bản thử nghiệm. Tự sửa lỗi, kiểm thử và cập nhật tiến độ. Chỉ gộp các vướng mắc bắt buộc cần tôi vào một lần hỏi.

| Tài liệu | Nội dung |
|---|---|
| [AGENTS.md](AGENTS.md) | Quy tắc ECC, phân công, tự chủ và xác nhận |
| [PROJECT.md](PROJECT.md) | Mục tiêu, giới hạn, trải nghiệm và ngân sách |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Dòng dữ liệu, API và vòng đời |
| [TRAINING.md](TRAINING.md) | Dữ liệu, nhãn, huấn luyện ngoài thiết bị |
| [tools/README.md](tools/README.md) | Ghi mẫu có chọn lọc và đo ngoại tuyến |
| [TESTING.md](TESTING.md) | Kiểm thử và ngưỡng nghiệm thu |
| [TASKS.md](TASKS.md) | Công việc, phụ thuộc, điều kiện hoàn tất |
| [PROGRESS.md](PROGRESS.md) | Bằng chứng và điểm tiếp tục |
