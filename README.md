# PenWord

Ứng dụng Android thử nghiệm cho người muốn chép bài trên mặt bàn bằng bút không mực rồi lưu văn bản tiếng Việt vào Word.

**Mốc 0.1** đã có mã nguồn cho nhập nét cảm ứng, theo dõi dấu xanh bằng camera sau, nhận dạng từng dòng, sửa một bản nháp và xuất DOCX. [Bản dựng Android #3](https://github.com/DuyCamel/PenWord/actions/runs/50498213120) đã qua kiểm thử JVM và tạo APK debug. Chưa xác nhận độ chính xác trên điện thoại. Xem [nhật ký kiểm chứng](PROGRESS.md) trước khi dùng. Tính năng tự nhận ra lúc nhấc bút và suy ngược chữ khi chỉ thấy đuôi bút vẫn đang nghiên cứu.

## Dùng thử sau khi build

1. Mở app, chọn **Tải tiếng Việt** khi có mạng. Sau thông báo sẵn sàng, bật chế độ máy bay để kiểm tra.
2. Viết “Tôi đi học” vào vùng trắng bằng tay. Chọn **Chốt dòng**. Kiểm tra dấu tiếng Việt và sửa trực tiếp trong ô bản nháp.
3. Dán một vòng xanh lam sát ngòi bút đầu nhựa. Đặt máy cố định nhìn xuống bàn, tránh vật xanh khác. Bật camera và cấp quyền khi được hỏi.
4. Dùng tay còn lại **giữ nút khi ngòi chạm bàn**, thả khi nhấc. Quan sát nét ở ô bên cạnh. Dùng **Bỏ nét cuối** nếu cần. Chốt dòng trước khi đổi chế độ.
5. Chọn **Xuất Word**, đặt tên tệp và lưu vào thư mục cục bộ. Mở bằng Word để kiểm tra. Hãy xuất trước khi thay nội dung bản nháp. Nét chưa chốt có thể mất khi ứng dụng bị đóng.

## Dựng ứng dụng

Mở thư mục có settings.gradle.kts. Cần JDK 17, Gradle 8.9 trên PATH, Android SDK Platform 35, Build Tools 34.0.0 và đường dẫn SDK hợp lệ. Bản này chưa kèm Gradle Wrapper. Lần build đầu cần mạng để tải thư viện.

```sh
gradle --no-daemon testDebugUnitTest assembleDebug
```

APK dự kiến nằm tại `app/build/outputs/apk/debug/app-debug.apk`. Workflow Android trong GitHub Actions cũng chạy lệnh trên khi push hoặc mở pull request. Nếu thành công, tải artifact **PenWord-debug** trong lần chạy tương ứng. Bản debug phục vụ kiểm thử.

## Hướng dẫn cho Codex

Mở repo trong VS Code ở máy có ECC và agent con. Có thể giao một lần bằng câu sau.

> Đọc AGENTS.md, dùng ECC đã cài để chia việc. Giao mọi lệnh cho agent thực thi, tiếp tục từ PROGRESS.md và TASKS.md đến khi hoàn thành các mục khả thi của bản thử nghiệm. Tự sửa lỗi, kiểm thử và cập nhật tiến độ. Chỉ gộp các vướng mắc bắt buộc cần tôi vào một lần hỏi.

| Tài liệu | Nội dung |
|---|---|
| [AGENTS.md](AGENTS.md) | Quy tắc ECC, phân công, tự chủ và xác nhận |
| [PROJECT.md](PROJECT.md) | Mục tiêu, giới hạn, trải nghiệm và ngân sách |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Dòng dữ liệu, API và vòng đời |
| [TRAINING.md](TRAINING.md) | Dữ liệu, nhãn, huấn luyện ngoài thiết bị |
| [TESTING.md](TESTING.md) | Kiểm thử và ngưỡng nghiệm thu |
| [TASKS.md](TASKS.md) | Công việc, phụ thuộc, điều kiện hoàn tất |
| [PROGRESS.md](PROGRESS.md) | Bằng chứng và điểm tiếp tục |
