# Đo nhận dạng tiếng Việt trên thiết bị thật

[Bộ 30 câu](sentences.txt) dành riêng cho lần đánh giá độc lập theo [TESTING.md, mục 3](../TESTING.md#3-đánh-giá-nhận-dạng-có-đối-chứng). Không dùng để huấn luyện, chỉnh ngưỡng, chọn mô hình hoặc chạy thử nét giả. Người chép được xem câu chuẩn. Không cung cấp câu cho bộ nhận dạng.

## Phần cần người viết và thiết bị

1. Chuẩn bị mô hình tiếng Việt, bật chế độ máy bay, tắt Wi-Fi rồi mở lại ứng dụng. Ghi thiết bị, phiên bản, ánh sáng và cách đặt camera.
2. Cùng một người chép đủ 30 câu bằng cảm ứng (`touch`), vòng màu và nút giữ (`marker`), rồi trên giấy (`paper`). Đảo thứ tự phương thức giữa các phiên. Giữ nguyên số, dấu câu, chữ hoa và dấu thanh. Dùng số dòng trong tệp làm mã `01` đến `30`, không chép mã vào bài.
3. Ghi đề xuất đầu tiên trước khi chọn hoặc sửa. Nếu không có kết quả, ghi `raw` bằng `null` và vẫn tính câu đó. Ghi văn bản cuối cùng, thời gian từ khi bắt đầu viết đến lúc chốt và phần thời gian dành cho sửa. Chỉ lưu kết quả khi người viết đồng ý.

Các chế độ `auto` và `masked` cần bộ dự đoán và dữ liệu đối chứng riêng. Nét giả trên máy ảo không thay thế phép đo này. Chưa có kết quả từ bộ 30 câu.

## Nhập và chấm ngoại tuyến

Tạo `captures/lines.jsonl` bằng UTF-8 trên máy cá nhân. Mỗi lượt chép chiếm một dòng JSON. Dùng mã phiên ẩn danh và giữ từng bộ ba `session`, `mode`, `line` duy nhất. Ví dụ sau dùng câu và thời gian giả ngoài bộ đo.

```jsonl
{"session":"demo","mode":"touch","line":"00","reference":"Bút xanh.","raw":"But xanh.","final":"Bút xanh.","seconds":8,"correction_s":2}
{"session":"demo","mode":"marker","line":"00","reference":"Bút xanh.","raw":null,"final":"Bút xanh.","seconds":12,"correction_s":7}
{"session":"demo","mode":"paper","line":"00","reference":"Bút xanh.","final":"Bút xanh.","seconds":6,"correction_s":0}
```

Từ thư mục gốc, chạy `python tools/measure.py text captures/lines.jsonl`. Đối chiếu đủ mã câu theo từng chế độ trước khi báo [CER, thời gian sửa và tốc độ](../tools/README.md#đọc-chữ-và-thời-gian-sửa). Công cụ gộp các phiên theo chế độ, nên dùng tệp riêng cho từng người nếu so sánh cá nhân. Chỉ ghi số liệu tổng hợp vào nhật ký dự án. Giữ bài viết, tệp đo và video ngoài Git.
