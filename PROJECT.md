# PenWord · Đặc tả sản phẩm

Tên ban đầu của ý tưởng là DeskInk. Dự án dùng tên PenWord theo kho DuyCamel/PenWord.

## Mục tiêu sử dụng

Người học cầm bút hết mực hoặc bút đầu nhựa, viết lên cùng một khoảng bàn, xem lại nét và nhận văn bản tiếng Việt để chỉnh sửa trong Word. Sau bước chuẩn bị mô hình, buổi học phải thực hiện được khi điện thoại ở chế độ máy bay. Không yêu cầu đăng nhập, máy chủ, API trả phí hay bút điện tử.

**Bản thử nghiệm trả lời hai câu hỏi.** Khi biết chính xác lúc chạm và nhấc bút, quỹ đạo từ camera có đủ tốt để đọc được dấu tiếng Việt không? Khi tính cả thời gian sửa lỗi, người học có theo kịp tốc độ chép bài của chính mình không?

## Phạm vi hiện tại

Ứng dụng đã có đường nhập cảm ứng, theo dõi vòng xanh lam bằng camera sau, căn mặt bàn, duyệt từng dòng, thư viện nhiều bài và xuất Word. Các mốc dưới đây là mục tiêu sản phẩm. Xem [bằng chứng kiểm thử](PROGRESS.md) theo từng thiết bị. Nét cảm ứng giả trên máy ảo chỉ giúp kiểm tra luồng sử dụng. Cần người viết thật để [đo CER và thời gian sửa](tools/README.md#đọc-chữ-và-thời-gian-sửa) riêng cho từng cách nhập.

Với camera, người viết vẫn phải giữ nút để báo tiếp xúc. Vị trí được theo dõi là tâm vòng màu, có thể lệch so với ngòi. Suy ra ngòi bị che, tự phát hiện tiếp xúc và nhập mô hình riêng vẫn thuộc phần nghiên cứu.

## Trình tự thử với người dùng

| Hoàn cảnh | Thao tác và phản hồi kỳ vọng |
|---|---|
| Chuẩn bị | Tải mô hình một lần, kiểm tra nhận dạng cảm ứng trước khi bật camera |
| Mở bài | Mở menu ở tên bài để tạo hoặc chọn bài, nhập môn, tiêu đề và ngày nếu cần |
| Bắt đầu viết | Đặt camera vuông góc vùng viết, nhận diện dấu màu gần ngòi, có thể [căn bốn góc](tools/README.md#sai-số-bốn-góc-và-tâm-bàn) khi vùng nét trống. So sánh nét hiển thị với thao tác |
| Viết thêm dấu | Thả nút để di chuyển, giữ lại để chấm hoặc thêm dấu. Không tự chốt dòng trong lúc tạm dừng |
| Camera bị che | Kết thúc đoạn hiện tại để tránh vẽ một đường dài nối hai điểm rời |
| Chốt dòng | Chọn **Chốt dòng**, duyệt hoặc sửa đề xuất rồi xác nhận. Có thể giữ nét để viết tiếp. Nếu nhận dạng thất bại, nét vẫn còn |
| Xem lại | Đặt con trỏ vào dòng, mở menu để xem nét và bản duyệt đầu tiên hoặc sửa nội dung. Có thể hoàn tác một bước trong bài đang mở |
| Kết thúc | Chọn nơi lưu DOCX và kiểm tra văn bản mở lại được. Tệp có tiêu đề, môn, ngày nếu đã nhập và các dòng hiện tại. Nếu hủy hoặc ghi lỗi, bài gốc vẫn còn |

## Các mốc sản phẩm

**0.1 · Thử độ chính xác.** Dùng một bản nháp, một dấu màu, nút đánh dấu tiếp xúc, một ngôn ngữ và một định dạng xuất. Không lưu khung hình. Chưa dùng kết quả chưa kiểm chứng cho buổi học quan trọng.

**0.2 · Thay vở.** Thêm thư viện môn học, tiêu đề, ngày, lưu tự động từng dòng gồm nét gốc, văn bản và bản sửa. Hỗ trợ hoàn tác, xem lại, tiếp tục bài cũ, hiệu chỉnh bốn góc và tỉ lệ vùng viết. Có thể thử vùng 15 × 10 cm. Chỉ coi kích thước này là gợi ý ban đầu.

**Nghiên cứu · Viết tự nhiên.** Mô hình phân loại chạm bàn cần vượt cách đơn giản trên dữ liệu phiên mới. Đánh giá riêng chế độ chỉ nhìn thấy thân bút. Khi kết quả không chắc chắn, hiển thị nét để người dùng sửa. Không tự bổ sung kiến thức vào bài chép. Công thức toán, hình vẽ và tóm tắt nằm ngoài bản 0.1.

## Dự trù tài nguyên

| Hạng mục | Dự trù ban đầu | Cách kiểm chứng |
|---|---|---|
| App sau cài và tải tiếng Việt | 50–100 MB, đã bao gồm phần mô hình | Đo trước và sau khi tải trên cùng thiết bị |
| Nhận dạng tiếng Việt | Khoảng 20 MB theo tài liệu ML Kit cho mỗi ngôn ngữ | Theo dõi dung lượng thực tế của mô hình đang dùng |
| RAM | Mục tiêu dưới 400 MB khi thu nét | Đo PSS trong buổi 15 phút, ghi kèm máy và cấu hình |
| Quỹ đạo | Khoảng 3,46 MB/giờ ở 60 điểm/giây, mỗi điểm 16 byte | Đo tệp kho thực tế, gồm cả văn bản, thông tin dòng và nét |
| Video huấn luyện | 1,8 GB/giờ ở 4 Mb/giây | Chỉ quay riêng khi chủ máy đồng ý. Ứng dụng không lưu khung hình |

Các con số trong bảng là dự trù. Kho hiện đọc và ghi cả thư viện nên cần đo thêm khi số bài tăng trên điện thoại thật. Không suy ra dung lượng dữ liệu cần thiết để đạt chất lượng từ các con số này. Tải mô hình một lần có thể phải lặp lại khi đổi máy hay xóa dữ liệu.

## Nguồn tham khảo

- [ML Kit Digital Ink cho Android](https://developers.google.com/ml-kit/vision/digital-ink-recognition/android)
- [Danh sách ngôn ngữ ML Kit](https://developers.google.com/ml-kit/vision/digital-ink-recognition/base-models)
- [CameraX ImageAnalysis](https://developer.android.com/media/camera/camerax/analyze)
