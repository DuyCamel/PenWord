# PenWord · Kiến trúc Android

**Trạng thái tài liệu** — Đây là thiết kế và tiêu chí tích hợp. Đối chiếu [nhật ký dự án](PROGRESS.md) để biết phần nào đã chạy qua kiểm thử. Các tên khối bên dưới mô tả trách nhiệm và có thể được triển khai trong cùng một module Kotlin.

## 1. Ranh giới của bản thử nghiệm

Dùng điện thoại cố định, nhìn gần vuông góc xuống mặt bàn. Đặt một vòng màu xanh lam gần đầu bút không mực. Dùng tay còn lại giữ nút khi ngòi chạm bàn và thả nút lúc nhấc bút. Nhờ vậy có thể đánh giá riêng độ chính xác theo dõi trước khi tự động hóa tiếp xúc.

| Tầng | Bản thử nghiệm | Mục tiêu tiếp theo |
|---|---|---|
| Thu nét | Camera sau theo dõi màu xanh lam, nhập bằng màn hình cảm ứng để đối chứng | Theo dõi nhiều dấu mốc, suy ra ngòi ngay cả khi bị che |
| Tiếp xúc | Nút giữ thủ công, ngắt khi mất bám | Dự đoán chạm và nhấc trên thiết bị |
| Văn bản | Google ML Kit Digital Ink tiếng Việt cho từng dòng, cho phép sửa | Xếp hạng phương án theo từ vựng từng môn |
| Lưu bài | Lưu nội bộ và xuất văn bản DOCX | Lịch sử nhiều môn, xem lại nét từng dòng |
| Huấn luyện | Chưa cần huấn luyện để thử nhận dạng | Thu mẫu tùy chọn và huấn luyện bên ngoài điện thoại |

Chế độ chỉ thấy thân bút trong clip “TOP SECRET” là một thí nghiệm riêng. Khi cổ tay xoay quanh ngòi đang đứng yên, đuôi bút vẫn có thể vẽ thành một cung. Vì vậy cần đo sai số vị trí ngòi trước khi dùng kết quả này để nhận dạng.

## 2. Đường đi của dữ liệu

```mermaid
flowchart TD
    A[CameraX] --> B[Tìm vùng xanh lam]
    B --> C{Còn bám bút?}
    C -->|Có| D{Đang giữ nút?}
    C -->|Mất dấu| E[Kết thúc nét]
    D -->|Có| F[Thêm điểm]
    D -->|Không| E
    G[Cảm ứng] --> H[Bộ đệm nét theo dòng]
    F --> H
    E --> H
    H --> I[Hiển thị nét]
    H --> J[Digital Ink tiếng Việt]
    J --> K[Người dùng sửa và chốt]
    K --> L[Lưu bài trên máy]
    L --> M[Xuất DOCX]
```

### Camera và hình học

- Gắn CameraX vào vòng đời màn hình. Khi rời màn hình, dừng phân tích và kết thúc nét đang viết. Nếu từ chối quyền camera, giữ lối nhập bằng cảm ứng.
- Ưu tiên khung mới nhất khi xử lý chậm. Đọc đúng định dạng và khoảng cách byte giữa các hàng, các điểm ảnh. Đóng mỗi `ImageProxy` trong `finally`, kể cả khi phát hiện lỗi.
- Bản đầu chọn cụm xanh lam lớn nhất trong giới hạn diện tích. Khi có nhiều vật cùng màu, thử ưu tiên cụm gần vị trí hợp lệ trước đó. Tránh lấy trung bình tất cả điểm xanh khi trong ảnh có thêm bìa sách hoặc áo cùng màu. Nếu chưa đủ tin cậy, hiện cảnh báo mất bám.
- Áp dụng hướng xoay, vùng cắt và tỉ lệ hiển thị nhất quán. Vẽ thử chữ L ở các góc để phát hiện lệch trục hoặc ảnh bị lật. Duy trì cùng tỉ lệ theo hai trục để chữ tròn không thành hình bầu dục.
- Giảm độ nghiêng camera trước khi thử biến đổi phối cảnh bốn góc. Phép biến đổi trên mặt bàn không bù được toàn bộ độ lệch của một vòng màu nằm cao hơn mặt bàn. Đo độ lệch khi đổi góc cầm bút.
- Chỉ làm mượt trong cùng một nét. Đặt lại bộ lọc khi nhấc bút để giữ dấu chấm, dấu nặng và nét ngang tách rời.

### Dữ liệu giữa các khối

| Đối tượng logic | Nội dung tối thiểu | Bất biến |
|---|---|---|
| Điểm | Tọa độ x, y và thời gian tương đối theo mili giây | Tọa độ hữu hạn, thời gian không lùi |
| Nét | Danh sách điểm từ một lần tiếp xúc | Cho phép nét một điểm, bỏ nét rỗng |
| Dòng nháp | Các nét, phiên bản sửa, văn bản đề xuất và văn bản đang sửa | Kết quả trả về muộn không được ghi đè bản sửa mới |
| Dòng đã chốt | Thứ tự, nội dung đã duyệt, tham chiếu nét nếu có | Lưu thành công trước khi xóa vùng nháp |
| Bài | Định danh, tiêu đề, các dòng theo thứ tự | Xuất đúng thứ tự và Unicode của bản đã lưu |

Chuyển thời gian camera từ nano giây sang mili giây tương đối với đầu phiên. Tránh trừ trực tiếp hai mốc camera và cảm ứng nếu chưa xác nhận chúng dùng cùng cơ sở thời gian. Xử lý sự kiện trên một luồng tuần tự hoặc chuyển dữ liệu bất biến về luồng giao diện.

### Máy trạng thái tiếp xúc

| Sự kiện | Xử lý |
|---|---|
| Giữ nút và nhận điểm hợp lệ đầu tiên | Mở nét mới |
| Còn giữ và còn bám | Nối điểm vào nét hiện tại |
| Thả nút, hủy chạm, đổi chế độ, rời màn hình | Kết thúc nét, xóa trạng thái giữ |
| Điểm biến mất khi đang giữ | Kết thúc nét và báo gián đoạn |
| Bắt lại được bút khi còn giữ | Mở đoạn mới, không vẽ qua khoảng mất dấu |

### Nhận dạng và xử lý ngoại tuyến

1. Kiểm tra mô hình ngôn ngữ `vi` khi khởi động. Nếu thiếu, cho phép tải khi có Internet và giữ khả năng nhập thủ công khi mất mạng.
2. Chuyển từng nét thành một `Ink.Stroke`, giữ thứ tự viết. Mỗi lần nhận dạng dùng một bản sao bất biến của dòng nháp.
3. Chỉ áp dụng kết quả cho đúng bài, đúng dòng và đúng phiên bản. Nếu người dùng thêm dấu hoặc gõ sửa khi tác vụ đang chạy, bỏ kết quả cũ.
4. Khi không có phương án, giữ nét và cho phép viết thêm, thử lại hoặc nhập bằng bàn phím. Giải phóng bộ nhận dạng khi hết vòng đời sử dụng.

Hoạt động ngoại tuyến được kiểm tra sau khi mô hình đã có trên máy. Lần tải đầu, cài lại ứng dụng hoặc xóa dữ liệu có thể cần mạng. Không gửi khung hình, âm thanh hoặc nội dung bài tới máy chủ dự án.

## 3. Lưu cục bộ và xuất Word

Lưu bài trong bộ nhớ riêng của ứng dụng. Ghi nguyên tử từng lần chốt, báo lỗi nếu thiếu dung lượng và giữ bản nháp khi ghi thất bại. Với một bài, tệp văn bản nội bộ có thể đáp ứng bản thử. Khi có nhiều môn và lịch sử nét, cân nhắc Room cùng tệp nét chứa mã phiên bản định dạng.

Dùng bộ chọn tạo tài liệu của Android để người dùng chọn đích lưu. Loại MIME là `application/vnd.openxmlformats-officedocument.wordprocessingml.document`. Một gói DOCX tối thiểu chứa ba mục ZIP sau.

| Mục | Trách nhiệm |
|---|---|
| `[Content_Types].xml` | Khai báo kiểu nội dung cho quan hệ và tài liệu chính |
| `_rels/.rels` | Trỏ quan hệ officeDocument tới `word/document.xml` |
| `word/document.xml` | Mỗi dòng thành một đoạn Word có thể sửa, văn bản UTF-8 |

Thoát ký tự đặc biệt XML đúng một lần, loại mã điều khiển không hợp lệ và dùng `xml:space="preserve"` nếu cần giữ khoảng trắng. Hủy hộp thoại xuất hoặc ghi thất bại phải giữ nguyên bài gốc. Chỉ thông báo thành công sau khi luồng ZIP được đóng thành công.

## 4. Tài liệu liên quan

- [Lộ trình huấn luyện ngoài điện thoại](TRAINING.md)
- [Cách kiểm tra từng khâu](TESTING.md)
- [CameraX — Phân tích khung hình](https://developer.android.com/media/camera/camerax/analyze)
- [Google ML Kit — Digital Ink trên Android](https://developers.google.com/ml-kit/vision/digital-ink-recognition/android)
- [Google ML Kit — Mã ngôn ngữ](https://developers.google.com/ml-kit/vision/digital-ink-recognition/base-models)
