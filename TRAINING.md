# PenWord · Dữ liệu và huấn luyện

**Bản thử nghiệm dùng mô hình tiếng Việt có sẵn.** Có thể kiểm tra nhận dạng bằng cảm ứng, sau đó dùng camera và nút đánh dấu tiếp xúc mà chưa phải thu tập huấn luyện. Tài liệu này là kế hoạch thí nghiệm cho các lỗi đo được trong [kiểm thử](TESTING.md). Chưa có số liệu chứng minh dung lượng tối thiểu hoặc độ chính xác của mô hình tự huấn luyện.

Các [công cụ ngoại tuyến](tools/README.md) hỗ trợ đo sai số mặt bàn, chấm chữ, ghi mẫu từ video có sẵn và đánh giá tiếp xúc. Mọi bước thu video và chạy thí nghiệm đều do chủ máy chủ động thực hiện. Ứng dụng Android chỉ lưu nét và bài trong kho riêng. Khi duyệt dòng, ô đo mặc định tắt. Nếu người viết đồng ý đo, ứng dụng lưu thêm đề xuất đầu tiên trước khi sửa. Có thể xem và xóa dữ liệu đo của dòng trong menu **Xem nét và sửa dòng tại con trỏ**. Tệp DOCX chứa văn bản đã sửa và thông tin bài.

## 1. Chọn bài toán theo lỗi

| Dấu hiệu | Phép thử rẻ nhất | Dữ liệu cần nếu vẫn lỗi |
|---|---|---|
| Đường thừa nối hai chữ hoặc nối vào dấu | Dùng nút giữ và thả đúng lúc nhấc bút | Chuỗi theo thời gian kèm nhãn tiếp xúc |
| Mất dấu nặng, nhòe nét nhỏ | Đặt camera gần hơn, kiểm tra số khung hình thực và thử giữ chấm một điểm | Quỹ đạo có tọa độ ngòi đối chứng |
| Vòng màu bị nhầm với nền | Dọn vật xanh lam, thử nhiều ánh sáng và giới hạn vùng viết | Ảnh có nhãn vị trí bút và ảnh không có bút |
| Chỉ thấy thân trên và vẽ sai | So sánh với góc quay thấy ngòi, thử đổi độ nghiêng bút | Hai góc quay đồng bộ hoặc ảnh đầu vào đã che vùng ngòi |
| Nét đúng nhưng từ sai | Kiểm tra mô hình `vi`, thứ tự nét và viết thử bằng cảm ứng | Nét gốc, danh sách đề xuất và văn bản được duyệt |

Đặt ưu tiên cho lỗi hay gặp nhất trong buổi chép bài. Một từ được sửa đúng không xác định thời điểm nhấc bút. Bộ sửa từ và bộ nhận biết tiếp xúc cần nhãn khác nhau. Đo riêng [sai số hình học](tools/README.md#sai-số-bốn-góc-và-tâm-bàn) và [lỗi chữ trước sửa](tools/README.md#đọc-chữ-và-thời-gian-sửa).

## 2. Thu mẫu cho cá nhân

1. **Đặt thiết bị.** Cố định điện thoại chính theo góc sẽ dùng khi học. Khi thử chế độ chỉ thấy thân bút, đặt thêm camera nhìn rõ ngòi. Quay vùng bàn cá nhân, tránh thu người khác và tắt âm thanh nếu không dùng.
2. **Căn thời gian và không gian.** Đặt bốn mốc cố định trên bàn. Tạo tín hiệu nhìn thấy ở cả hai camera đầu và cuối mỗi phiên, chẳng hạn chớp sáng trong vùng quay. Kiểm tra độ trôi đồng hồ. Dùng tọa độ mặt bàn chung khi so sánh hai góc.
3. **Ghi phiên ngắn.** Bắt đầu bằng 10 phiên, mỗi phiên 3–5 phút trong nhiều ngày. Đây là thử nghiệm quy trình thu nhãn. Thay đổi tốc độ viết, độ nghiêng bút và ánh sáng. Ghi cả tình huống không có bút, bút lơ lửng, che nhẹ và xoay thân trong lúc ngòi đứng yên.
4. **Gán nhãn.** Xem lại khung hình từ góc thấp hoặc lấy tín hiệu công tắc ở ngòi. Nút bấm tay còn lại chỉ là nhãn sơ bộ vì có thể trễ. Đánh dấu đoạn không quan sát được là `unknown` và loại khỏi phép tính tương ứng.
5. **Bảo vệ bản gốc.** Giữ video đối chứng riêng, cắt phần không cần thiết trước khi chuyển ra ngoài. Gỡ tên cá nhân và vị trí địa lý. Chỉ đồng bộ những phiên chủ máy chọn. Không đưa bộ dữ liệu cá nhân vào Git.

### Dữ liệu quan sát và nhãn

Mỗi phiên có một bảng thông tin thiết bị, độ phân giải, chiều vùng viết theo mm, kiểu bút, điều kiện sáng, cách căn thời gian và phiên bản nhãn. Xem [cách ghi mẫu, căn đồng hồ và tách phiên](tools/README.md#ghi-mẫu-và-tách-phiên). Lưu hai tệp JSONL riêng cho video quan sát và video đối chứng. Các số dưới đây là ví dụ giả với hai đồng hồ đã khớp.

Tệp quan sát vòng màu

```json
{"line":"l02","t_ms":1200,"obs":{"marker_x_px":332,"marker_y_px":183,"visible":true}}
{"line":"l02","t_ms":1233,"obs":{"marker_x_px":336,"marker_y_px":179,"visible":true}}
{"line":"l02","t_ms":1267,"obs":{"marker_x_px":null,"marker_y_px":null,"visible":false}}
```

Tệp nhãn đối chứng

```jsonl
{"line":"l02","t_ms":1200,"label":{"contact":"down","tip_x_mm":42.8,"tip_y_mm":11.6}}
{"line":"l02","t_ms":1233,"label":{"contact":"up","tip_x_mm":null,"tip_y_mm":null}}
{"line":"l02","t_ms":1267,"label":{"contact":"unknown","tip_x_mm":null,"tip_y_mm":null}}
```

Gốc tọa độ ở góc trên trái, x tăng sang phải, y tăng xuống dưới. Chỉ đưa trường quan sát được lúc sử dụng vào đầu vào mô hình. Giữ nhãn đúng và kết quả sửa văn bản ở phía đánh giá. Riêng thử nghiệm `masked`, che ngòi, vòng gần ngòi, mặt giấy và đáp án trước khi mở video. Dùng `shaft_x_px`, `shaft_y_px` cho phần thân còn thấy. Công cụ không tự xác minh nội dung vùng che.

## 3. Huấn luyện trên PC hoặc cloud

Ưu tiên thử trên máy cá nhân với dữ liệu đã được đồng ý sử dụng. [Thí nghiệm tiếp xúc trên máy tính](tools/README.md#thử-mô-hình-tiếp-xúc-trên-máy-tính) so sánh hồi quy logistic dùng quỹ đạo trong 300 ms gần nhất với quy tắc tốc độ. Chạy riêng từng chế độ, khớp hệ số trên `train`, chọn ngưỡng trên `dev`, rồi chấm `test`. Đọc số lần chạm, số lần nhấc và số mẫu thiếu dự đoán cùng F1. Một phiên quá ít sự kiện chưa đủ để kết luận chất lượng.

Chưa tích hợp mô hình tiếp xúc hay suy ra ngòi vào ứng dụng. Các điều kiện dưới đây áp dụng khi đánh giá và chuẩn bị tích hợp.

- Chia theo phiên và ngày, thí dụ 7 phiên huấn luyện, 1 phiên hiệu chỉnh và 2 phiên kiểm thử. Chia trước khi cắt cửa sổ hoặc tăng cường dữ liệu. Giữ toàn bộ video cùng lần viết, cả hai góc và mọi bản che ngòi trong cùng một tập.
- Ghi kết quả hiện tại để đối chiếu. Với tiếp xúc, thử quy tắc tốc độ và góc bút trước một mô hình chuỗi nhỏ như GRU. Thử cửa sổ 200–400 ms chỉ dùng hiện tại và quá khứ để tái hiện vận hành trực tiếp. Chuẩn hóa bằng thống kê của tập huấn luyện.
- Với tọa độ ngòi, đo sai số khi ngòi chạm bàn. Nếu sai số vẫn lớn khi đổi góc cầm, thử bố trí lại camera hoặc gắn thêm mốc trên thân. Một góc nhìn có thể thiếu thông tin về độ sâu.
- Dừng tối ưu dựa trên tập hiệu chỉnh. Đánh giá cuối trên phiên chưa từng dùng để chọn ngưỡng. Ghi cả lỗi dấu tiếng Việt, độ trễ, dung lượng và tác động đến pin.
- Chỉ tích hợp mô hình bổ trợ khi cải thiện rõ trên phiên mới. Xuất `.tflite` hoặc định dạng tương thích đã kiểm chứng. Lưu thứ tự đặc trưng, hệ số chuẩn hóa, tần số lấy mẫu, kiểu dữ liệu đầu vào, mã phiên bản và kết quả đối chứng. Đánh giá lại sau khi lượng tử hóa.
- Nhập mô hình qua tệp cục bộ, kiểm tra tính tương thích trước khi kích hoạt và giữ bản trước để quay lại. Khi mô hình lỗi, cho phép tiếp tục với nút tiếp xúc thủ công. PC hoặc cloud có thể tắt trong toàn bộ buổi học.

## 4. Tính dung lượng

| Dạng lưu | Giả định | Dung lượng thô ước tính cho một giờ |
|---|---|---:|
| Điểm dạng nhị phân | 16 byte/điểm × 60 điểm/giây | 3,46 MB |
| Một camera | Video nén 4 Mb/giây | 1.800 MB |
| Hai camera | Hai video nén 4 Mb/giây mỗi video | 3.600 MB |

Dùng đơn vị thập phân. JSONL, nhãn, bản sao và các lần lưu trọng số sẽ làm tăng dung lượng. Ví dụ 10 phiên × 5 phút × 2 camera ở mức trên cần gần 3 GB video. Dự trù riêng bộ nhớ huấn luyện theo kích thước ảnh, mô hình và số mẫu mỗi lượt. Dung lượng video không cho biết điện thoại cần bao nhiêu RAM.

[Tích hợp mô hình có sẵn trên Android](https://developers.google.com/ml-kit/vision/digital-ink-recognition/android) · [Thiết kế các khối xử lý](ARCHITECTURE.md)
