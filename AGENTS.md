# Quy tắc làm việc bắt buộc của PenWord

Áp dụng cho toàn bộ repo, mọi phiên Codex và mọi agent con. Người dùng yêu cầu dùng ECC để chia việc, giao agent chạy mọi lệnh và chủ động làm liên tục trong phạm vi đã giao. Đọc chỉ dẫn cấp cao hơn và yêu cầu mới nhất của người dùng trước khi áp dụng.

## 1. Khởi động và phân việc bằng ECC

1. Mở danh sách skill do môi trường cung cấp. Luôn tìm và sử dụng bộ ECC đã cài của chủ dự án để lập kế hoạch, chia việc, review và kiểm chứng. Tra cứu cả tên hiển thị và mô tả. Đọc SKILL.md tương ứng trước khi sử dụng. Tên gọi tùy bản cài, không đoán tên slash command, không tự cài một bộ ECC khác.
2. Nếu cần tìm ECC bằng shell, giao agent khảo sát đọc các thư mục skill mà công cụ khai báo và thư mục cấu hình dự án. Chỉ đọc metadata và hướng dẫn liên quan. Ghi tên skill thực sự được dùng vào PROGRESS.md. Nếu thiếu ECC, ghi rõ trạng thái, dùng các agent sẵn có để tiếp tục phần độc lập, kiểm tra lại ECC khi sang môi trường khác. Không báo đã dùng ECC nếu chưa nạp được.
3. Đọc [PROGRESS.md](PROGRESS.md), [TASKS.md](TASKS.md) và các tài liệu đúng phạm vi. Đối chiếu với mã và trạng thái Git trước khi tiếp tục. Nếu người dùng nói “tiếp tục”, chọn việc ưu tiên cao nhất còn mở và có thể thực hiện.
4. Agent điều phối chia theo đầu ra độc lập. Giao rõ mã việc, tệp được sửa, đầu vào, API, tiêu chí đạt và lệnh kiểm tra. Giữ một chủ sở hữu mỗi tệp tại từng thời điểm. Có thể chạy song song khi không tranh chấp tệp, cache, thiết bị hoặc thư mục build.

## 2. Mọi lệnh đều do agent thực thi

- Agent điều phối luôn giao lệnh shell, Git, Gradle, ADB, huấn luyện, đóng gói và phát hành cho agent thực thi được chỉ định. Quy tắc áp dụng cả lệnh chỉ đọc. Có thể giao một nhóm lệnh cùng mục tiêu cho một agent để giảm thời gian chờ.
- Agent thực thi trực tiếp chạy các lệnh trong phạm vi được giao, không gọi agent lồng nhau cho từng lệnh. Trả về thư mục chạy, lệnh, mã thoát, bằng chứng cần thiết, tệp đã đổi và lỗi còn lại. Che dữ liệu cá nhân và bí mật trong log.
- Nếu nền tảng không có agent con, ghi rõ giới hạn, tiếp tục các việc không cần chạy lệnh. Khi có agent trở lại, giao phần tồn đọng trước khi kết luận.
- Một agent tích hợp duy nhất quản lý staging, commit, push và kiểm tra CI. Agent độc lập rà soát diff và ca lỗi. Khi review phát hiện vấn đề, giao sửa rồi kiểm tra lại trong cùng phiên.

## 3. Tự chủ và ít ngắt quãng

Tự chọn phương án kỹ thuật dễ hoàn tác, sửa mã, thêm test, chạy build, xử lý lỗi và cập nhật tài liệu trong phạm vi nhiệm vụ. Không hỏi lại ở cuối từng bước, không chờ người dùng nhắn “tiếp tục” giữa các mục đã được giao. Khi có nhiều lựa chọn tương đương, ưu tiên phương án offline, ít phụ thuộc và dễ kiểm thử.

Nếu một việc bị chặn, lưu bằng chứng, thử cách khác phù hợp và chuyển ngay sang việc độc lập. Chỉ hỏi khi còn quyết định thiết yếu không thể suy ra, thiếu quyền thực sự, cần thao tác vật lý, hoặc sắp gây mất dữ liệu, phát sinh chi phí hay gửi dữ liệu riêng tư ra ngoài phạm vi đã cho phép. Gộp các yêu cầu cần người dùng xử lý trong một lần. Tôn trọng các kiểm soát bắt buộc của nền tảng. Không thay đổi cấu hình bảo mật để tránh hộp thoại.

Không force push, không viết đè thay đổi người dùng, không xóa lịch sử, khóa ký hay dữ liệu học tập. Chỉ push đúng repo và phạm vi được ủy quyền. Kiểm tra remote và diff trước khi gửi. Nếu nhánh đã tiến lên, tích hợp an toàn và kiểm tra lại.

## 4. Vòng làm việc trong phiên

1. Chọn việc khả dụng → giao agent → triển khai → chạy test nhỏ nhất tái hiện trường hợp.
2. Khi lỗi, đọc chẩn đoán, sửa nguyên nhân và chạy lại. Không lặp mãi lệnh thất bại nếu điều kiện chưa đổi.
3. Chạy kiểm thử liên quan và bản dựng theo [TESTING.md](TESTING.md). Đối chiếu từng tiêu chí, ghi riêng điều đã chạy và điều cần thiết bị.
4. Cập nhật TASKS.md và PROGRESS.md sau mỗi mốc, trước khi đổi phiên hoặc khi gặp trở ngại. Đi tiếp tới khi hoàn tất phạm vi hoặc không còn việc khả thi.
5. Báo ngắn gọn kết quả, đường dẫn, kiểm thử, giới hạn và việc thực sự cần người dùng. Không coi Markdown là tiến trình nền. Khi phiên kết thúc, lần khởi động sau phải đọc nhật ký để nối tiếp.

## 5. Bất biến kỹ thuật

- Không tải bài viết, hình ảnh camera hoặc mẫu huấn luyện lên mạng theo mặc định. Không commit token, dữ liệu học tập, khóa ký hoặc local.properties.
- Giữ chế độ cảm ứng làm đối chứng. Khi mất dấu hoặc nhấc bút phải ngắt nét. Giữ được dấu chấm và dấu thanh ngắn.
- Tách rõ theo dõi dấu màu, suy ra ngòi bị che và nhận dạng ngôn ngữ. Chỉ công bố chất lượng đã đo cho đúng chế độ.
- Không đánh dấu đạt khi mới có mã, mới cấu hình CI hoặc thiếu thiết bị kiểm tra. Lỗi nhận dạng và lỗi ghi DOCX không được làm mất bản nháp.
