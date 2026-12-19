# PenWord · Kiến trúc Android

Tài liệu mô tả [mã Android hiện tại](app/src/main/java/com/duycamel/penword/) và các mục tiêu tích hợp tiếp theo. Xem [nhật ký dự án](PROGRESS.md) để phân biệt kiểm thử JVM, máy ảo và thiết bị thật.

## 1. Ranh giới của bản thử nghiệm

Dùng điện thoại cố định, nhìn gần vuông góc xuống mặt bàn. Đặt một vòng màu xanh lam gần đầu bút không mực. Dùng tay còn lại giữ nút khi ngòi chạm bàn và thả nút lúc nhấc bút. Nhờ vậy có thể đánh giá riêng độ chính xác theo dõi trước khi tự động hóa tiếp xúc.

| Tầng | Bản thử nghiệm | Mục tiêu tiếp theo |
|---|---|---|
| Thu nét | Camera sau theo dõi vòng xanh lam, tùy chọn căn mặt bàn theo bốn góc, nhập cảm ứng để đối chứng | Theo dõi nhiều dấu mốc, suy ra ngòi ngay cả khi bị che |
| Tiếp xúc | Nút giữ thủ công, ngắt khi mất bám | Dự đoán chạm và nhấc trên thiết bị |
| Văn bản | Google ML Kit Digital Ink tiếng Việt, duyệt tối đa năm phương án và sửa từng dòng | Xếp hạng phương án theo từ vựng từng môn |
| Lưu bài | Thư viện cục bộ, môn, tên bài, ngày, nét từng dòng và xuất văn bản DOCX | Đo độ trễ và bộ nhớ khi thư viện lớn |
| Nghiên cứu | [Công cụ ngoại tuyến](tools/README.md) ghi nhãn video có sẵn, căn thời gian và chấm dự đoán | Đánh giá trên các phiên độc lập, huấn luyện bên ngoài điện thoại khi có dữ liệu |

Chế độ chỉ thấy thân bút trong clip “TOP SECRET” là một thí nghiệm riêng. Khi cổ tay xoay quanh ngòi đang đứng yên, đuôi bút vẫn có thể vẽ thành một cung. Vì vậy cần đo sai số vị trí ngòi trước khi dùng kết quả này để nhận dạng.

## 2. Đường đi của dữ liệu

```mermaid
flowchart TD
    A[CameraX] --> B[Tìm vùng xanh lam]
    B --> N[Căn mặt bàn nếu đã thiết lập]
    N --> C{Có điểm hợp lệ?}
    C -->|Có| D{Đang giữ nút?}
    C -->|Mất dấu| E[Kết thúc nét]
    D -->|Có| F[Thêm điểm]
    D -->|Không| E
    G[Cảm ứng] --> H[Bộ đệm nét theo dòng]
    F --> H
    E --> H
    H --> I[Hiển thị nét]
    H --> O[Lưu nét chưa chốt trên máy]
    H --> J[Digital Ink tiếng Việt]
    J --> K[Người dùng sửa và chốt]
    K --> L[Lưu bài trên máy]
    L --> M[Xuất DOCX]
```

### Camera và hình học

- Gắn CameraX vào vòng đời màn hình. Khi rời màn hình, dừng phân tích và kết thúc nét đang viết. Nếu từ chối quyền camera, giữ lối nhập bằng cảm ứng.
- Ưu tiên khung mới nhất khi xử lý chậm. Đọc đúng định dạng và khoảng cách byte giữa các hàng, các điểm ảnh. Đóng mỗi `ImageProxy` trong `finally`, kể cả khi phát hiện lỗi.
- `BlueMarker` tách các cụm xanh lam liên thông trên hai mặt phẳng màu của ảnh YUV. Chọn cụm lớn nhất từ 16 điểm ảnh đến 1/16 diện tích vùng cắt. Vật cùng màu lớn hơn bút vẫn có thể làm sai vị trí. Ưu tiên cụm gần vị trí trước đó là hướng thử tiếp theo.
- Áp dụng hướng xoay, vùng cắt và tỉ lệ hiển thị nhất quán. Vẽ thử chữ L ở các góc để phát hiện lệch trục hoặc ảnh bị lật. Duy trì cùng tỉ lệ theo hai trục để chữ tròn không thành hình bầu dục.
- `DeskCalibration` biến đổi phối cảnh từ bốn vị trí vòng màu sang hình chữ nhật có tỉ lệ theo kích thước bàn. Điểm ngoài vùng đã căn được xử lý như mất dấu. Cấu hình chỉ áp dụng cho lần bật camera hiện tại. Giảm độ nghiêng trước khi căn và [đo lại bốn góc cùng tâm bàn](tools/README.md#sai-số-bốn-góc-và-tâm-bàn). Vòng nằm cao hơn mặt bàn vẫn có thể lệch khi đổi góc cầm.
- `PenCamera` bỏ kết quả đang phân tích qua thời điểm bấm hoặc thả nút. `Pad` giữ tỉ lệ theo điểm đầu dòng và cho phép nét một điểm. Nếu thêm bộ lọc, chỉ làm mượt trong cùng một nét và đặt lại khi nhấc bút để giữ dấu chấm, dấu nặng và nét ngang tách rời.

### Dữ liệu giữa các khối

| Đối tượng logic | Nội dung tối thiểu | Bất biến |
|---|---|---|
| Điểm | Tọa độ x, y và thời gian tương đối theo mili giây | Tọa độ hữu hạn, thời gian không lùi |
| Nét | Danh sách điểm từ một lần tiếp xúc | Cho phép nét một điểm, bỏ nét rỗng |
| Dòng nháp | Các nét, phiên bản sửa, văn bản đề xuất và văn bản đang sửa | Kết quả trả về muộn không được ghi đè bản sửa mới |
| Dòng đã chốt | Thứ tự, nội dung đã duyệt, tham chiếu nét nếu có | Lưu thành công trước khi xóa vùng nháp |
| Bài | Vị trí trong thư viện, môn, tiêu đề, ngày, dòng theo thứ tự và nét chưa chốt | Xuất đúng thứ tự và Unicode của bản đang mở |

CameraX cung cấp mốc nano giây. `PenCamera` đổi sang mili giây. `InkClock` lấy mốc đầu dòng và đặt lại gốc khi khôi phục để giữ khoảng cách thời gian giữa các điểm mới kể cả sau khi khởi động lại máy. Không trừ trực tiếp đồng hồ camera và cảm ứng. Luồng giao diện nhận điểm từ luồng phân tích và chuyển bản sao bất biến cho bộ lưu.

### Máy trạng thái tiếp xúc

| Sự kiện | Xử lý |
|---|---|
| Giữ nút và nhận điểm hợp lệ đầu tiên | Mở nét mới |
| Còn giữ và còn bám | Nối điểm vào nét hiện tại |
| Thả nút, hủy chạm, đổi chế độ, rời màn hình | Kết thúc nét, xóa trạng thái giữ |
| Điểm biến mất khi đang giữ | Kết thúc nét và báo gián đoạn |
| Bắt lại được bút khi còn giữ | Mở đoạn mới, không vẽ qua khoảng mất dấu |
| Phiên camera kết thúc khi dòng còn nét | Giữ nét để chốt hoặc bỏ trước khi mở camera mới, tránh trộn hai hệ tọa độ |

### Nhận dạng và xử lý ngoại tuyến

1. Kiểm tra mô hình ngôn ngữ `vi` khi khởi động. Nếu thiếu, cho phép tải khi có Internet và giữ khả năng nhập thủ công khi mất mạng.
2. Chuyển từng nét thành một `Ink.Stroke`, giữ thứ tự viết. Mỗi lần nhận dạng dùng một bản sao bất biến của dòng nháp.
3. Chỉ áp dụng kết quả cho đúng bài, đúng dòng và đúng phiên bản. Nếu người dùng thêm dấu hoặc gõ sửa khi tác vụ đang chạy, bỏ kết quả cũ.
4. `VietInk` giới hạn một lần nhận dạng trong 30 giây. Nếu hết thời gian hoặc không có phương án, giữ nét và cho phép viết thêm, thử lại hoặc nhập bằng bàn phím. Giải phóng bộ nhận dạng khi hết vòng đời sử dụng.
5. Người dùng có thể chọn và sửa đề xuất, chốt dòng hoặc giữ nét. Mỗi dòng lưu văn bản đã duyệt lần đầu, văn bản hiện tại và nét. Chỉ khi người dùng chọn đo dòng đó, ứng dụng mới lưu thêm đề xuất đầu tiên trước sửa. Khi gộp dòng, giữ các tập nét theo hệ tọa độ riêng.
6. Trong **Xem nét và sửa dòng tại con trỏ**, người dùng có thể xem và xóa đề xuất đo. Xác nhận xóa sẽ bỏ đề xuất của mọi phần đã gộp trong dòng đó. Sau khi ghi thành công, ứng dụng bỏ lịch sử hoàn tác để tránh khôi phục dữ liệu đo. Văn bản hiện tại, bản đã duyệt và nét vẫn còn.

Hoạt động ngoại tuyến được kiểm tra sau khi mô hình đã có trên máy. Lần tải đầu, cài lại ứng dụng hoặc xóa dữ liệu có thể cần mạng. Không gửi khung hình, âm thanh hoặc nội dung bài tới máy chủ dự án.

## 3. Lưu cục bộ và xuất Word

`NotebookSession` dùng một hàng đợi ghi cho cả khi Android tạo lại màn hình. Khi chưa có kho, ứng dụng đọc bản nháp cũ từ `SharedPreferences` mục `notes/draft` và giữ lại nguồn cũ. `NotebookStore` đọc định dạng 1 và 2, ghi định dạng 2. Khi kho không đọc được, màn hình khóa chỉnh sửa để tránh ghi đè bằng bài trống.

Khi sửa chữ, kết thúc nét hoặc đang viết kéo dài, ứng dụng gửi bản nháp đến luồng lưu. Trong lúc viết, các lần gửi cách nhau tối thiểu 750 ms, trừ lần kết thúc nét. Hàng đợi có thể gộp các bản sửa liên tiếp. Khi chốt, ứng dụng ghi bản còn nét trước, sau đó ghi bản đã duyệt. Mỗi lần ghi tạo `notebook.new` trong bộ nhớ riêng, đồng bộ tệp và thay `notebook.bin` bằng thao tác nguyên tử. Chỉ xóa nét trên màn hình khi chốt thành công. Khi hết chỗ, bản đang sửa còn trong bộ nhớ để thử lại. Phần chưa ghi xong vẫn có thể mất nếu tiến trình bị dừng.

Kho hiện đọc và ghi lại cả thư viện. Cần đo chi phí khi tích lũy nhiều giờ học trước khi quyết định chuyển sang lưu từng bài hoặc dùng Room.

Dùng bộ chọn tạo tài liệu của Android để người dùng chọn đích lưu. Loại MIME là `application/vnd.openxmlformats-officedocument.wordprocessingml.document`. Một gói DOCX tối thiểu chứa ba mục ZIP sau.

| Mục | Trách nhiệm |
|---|---|
| `[Content_Types].xml` | Khai báo kiểu nội dung cho quan hệ và tài liệu chính |
| `_rels/.rels` | Trỏ quan hệ officeDocument tới `word/document.xml` |
| `word/document.xml` | Tiêu đề, môn và ngày nếu có, sau đó mỗi dòng hiện tại thành một đoạn Word UTF-8 có thể sửa |

DOCX không chứa nét, bản duyệt cũ hay dữ liệu đo. Thoát ký tự đặc biệt XML đúng một lần, thay mã điều khiển không hợp lệ và dùng `xml:space="preserve"` để giữ khoảng trắng. Hủy hộp thoại xuất hoặc ghi thất bại phải giữ nguyên bài gốc. Chỉ thông báo thành công sau khi đóng cả luồng ZIP và luồng đích.

## 4. Tài liệu liên quan

- [Lộ trình huấn luyện ngoài điện thoại](TRAINING.md)
- [Cách kiểm tra từng khâu](TESTING.md)
- [CameraX — Phân tích khung hình](https://developer.android.com/media/camera/camerax/analyze)
- [Google ML Kit — Digital Ink trên Android](https://developers.google.com/ml-kit/vision/digital-ink-recognition/android)
- [Google ML Kit — Mã ngôn ngữ](https://developers.google.com/ml-kit/vision/digital-ink-recognition/base-models)
