# Đo PenWord ngoại tuyến

Các công cụ này chạy trên máy cá nhân bằng Python 3.10 trở lên và trình duyệt.
Mọi số bên dưới là ví dụ giả. Đọc [TESTING.md](../TESTING.md) và
[TRAINING.md](../TRAINING.md) trước khi lấy mẫu. Chỉ dùng dữ liệu bạn đồng ý đo.
Chạy lệnh từ thư mục gốc dự án. Đặt video, nhãn, tệp JSON và kết quả trong
`captures/` đã được Git bỏ qua hoặc ngoài repo. Dùng UTF-8 và mã phiên ẩn danh.

## Sai số bốn góc và tâm bàn

Bật camera khi vùng nét trống. Mở menu bài học, chọn **Căn mặt bàn**, nhập
chiều rộng và chiều cao thực theo mm. Đặt vòng màu lần lượt ở góc trái trên,
phải trên, phải dưới, trái dưới của vùng viết và bấm ghi từng góc. Bỏ căn
hoặc mở phiên camera mới để trở lại chế độ ban đầu.

Trên cùng góc máy, ghi tọa độ theo pixel của ảnh sau xoay và cắt, gốc trái trên.
Trong `captures/desk.json`, ghi bốn góc dùng để căn và **đo lại** bốn điểm góc
cùng điểm giữa. Không sao chép chính các điểm đã dùng để căn vào tập đánh giá.

```json
{"size_mm":[150,100],"corners_px":[[10,10],[160,10],[140,110],[30,110]],
 "probes":[{"xy_px":[11,11],"target_mm":[0,0]},
           {"xy_px":[159,10],"target_mm":[150,0]},
           {"xy_px":[141,109],"target_mm":[150,100]},
           {"xy_px":[30,111],"target_mm":[0,100]},
           {"xy_px":[85,68],"target_mm":[75,50]}]}
```

`python tools/measure.py calibrate captures/desk.json` in sai số Euclid từng
điểm, trung vị và p95 theo mm. Trước hiệu chỉnh dùng hình chữ nhật bao bốn
góc song song trục ảnh. Sau hiệu chỉnh dùng phép chiếu phối cảnh trên cùng
các mẫu. Phép đo vòng màu không chứng minh sai số ngòi thật khi đổi góc cầm.

## Đọc chữ và thời gian sửa

Mỗi dòng của `captures/lines.jsonl` là một lần chép, với mã dòng duy nhất
trong mỗi phiên và chế độ. Dùng `touch` cho cảm ứng, `marker` cho vòng màu
và nút giữ, `auto` cho tiếp xúc tự động, `masked` cho thân bút đã che ngòi,
`paper` cho đối chứng giấy. Dùng cùng bộ câu cho từng chế độ.

```jsonl
{"session":"s1","mode":"touch","line":"l01","reference":"Tôi đi học","raw":"Tôi di học","final":"Tôi đi học","seconds":12,"correction_s":3,"latency_ms":[32,45,50]}
{"session":"s2","mode":"paper","line":"l01","reference":"Tôi đi học","final":"Tôi đi học","seconds":10,"correction_s":0}
```

`python tools/measure.py text captures/lines.jsonl` trả chỉ số riêng theo
chế độ. CER là tổng khoảng cách Levenshtein trên chuỗi NFC giữ dấu trước sửa,
chia tổng số ký tự chuẩn. Đặt `raw` là `null` khi không nhận được chữ.
Số từ đúng mỗi dòng ước tính bằng số từ chuẩn trừ khoảng cách Levenshtein
theo từ sau sửa, tối thiểu bằng 0. Tách từ theo khoảng trắng. Tốc độ dùng tổng
thời gian gồm cả sửa và chốt. `correction_s` là phần dành cho sửa. Chỉ thêm
`latency_ms` khi có mẫu từ lúc chụp đến hiển thị cùng nguồn thời gian hoặc
đo bằng quay tốc độ cao. Mọi p95 dùng hạng làm tròn lên của 0,95 × số mẫu.
Chỉ số thiếu dữ liệu được ghi `null`.

## Ghi mẫu và tách phiên

1. Mở [recorder.html](recorder.html) trên máy, chọn video và loại mẫu. Trang
   không bật camera. Dừng video, chọn mã dòng rồi bấm vào vị trí vòng màu hoặc
   thân bút. Khi mất dấu, chọn **Không thấy dấu**. Bấm **Ghi mẫu** theo thời gian tăng dần.
2. Với chế độ `masked`, chuẩn bị sẵn video đã che ngòi, vòng gần ngòi, mặt
   giấy và đáp án. Công cụ không thể tự xác nhận vùng che. Lưu JSONL chủ động,
   chuyển vào `captures/` rồi tải lại trang trước khi đổi video.
3. Mở riêng góc đối chứng và chọn **Nhãn từ góc đối chứng**. Đánh dấu
   `down`, `up` hoặc `unknown` tại các mốc tương ứng. Chỉ nhập tọa độ ngòi
   theo mm đã quy về mặt bàn chung. Dùng cùng mã dòng với video quan sát.
   Bước 33 ms là bước tua, không đảm bảo khớp một khung hình.
4. Lập danh mục `captures/sessions.json` cho toàn bộ các phiên trước khi cắt
   cửa sổ. Ghi thêm thông tin máy, độ phân giải, kích thước bàn, bút, ánh sáng,
   cách căn đồng hồ và phiên bản nhãn theo TRAINING.md. Mỗi phần tử của
   `sync_ms` ghép thời gian video quan sát và thời gian video đối chứng theo ms.
   Dùng hai tín hiệu chung ở đầu và cuối phiên. Giữ các bản sao, góc quay và
   biến thể của cùng lần viết trong cùng tập.

```json
[{"session":"s1","day":"2026-12-01","split":"dev","mode":"marker","observations":"penword-marker.jsonl","labels":"penword-label.jsonl","sync_ms":[[0,100],[60000,60105]]}]
```

Các tệp đầu vào có một thời điểm mỗi dòng. Dưới đây là một dòng quan sát và
một dòng nhãn thuộc hai tệp riêng. Đổi `marker` thành `masked` trong danh
mục và dùng `shaft_x_px`, `shaft_y_px` thay hai trường vòng màu khi đã che ngòi.

```jsonl
{"line":"l01","t_ms":1000,"obs":{"visible":true,"marker_x_px":332,"marker_y_px":183}}
{"line":"l01","t_ms":1100,"label":{"contact":"down","tip_x_mm":42.8,"tip_y_mm":11.6}}
```

```sh
python tools/sessions.py prepare captures/sessions.json captures/prepared
python tools/sessions.py baseline captures/prepared/dev.obs.jsonl captures/speed.jsonl --px-s 100
python tools/sessions.py score captures/prepared/dev.truth.jsonl captures/speed.jsonl
```

Lệnh đầu tạo thư mục mới với hai tệp `obs` và `truth` riêng cho mỗi tập
`train`, `dev`, `test` có trong danh mục. Công cụ kiểm tra mã phiên, ngày
và đường dẫn giữa các tập, không phát hiện được bản sao đã đổi tên và sửa
metadata. Thời gian được căn tuyến tính. Báo cáo có độ trôi theo ms và số
mẫu chưa rõ. Chọn nhãn gần nhất cùng dòng trong ±50 ms theo đồng hồ quan sát.
Mốc thiếu nhãn hoặc không chắc chắn được loại khỏi phép đo và ngắt chuỗi sự kiện.
Kiểm tra trực quan lại mốc chạm và nhấc trên video trước khi dùng kết quả.

Lệnh thứ hai chỉ đọc quan sát. Quy tắc đối chứng dự đoán chạm khi tốc độ
giữa hai mẫu liên tiếp không vượt ngưỡng px/s. Mẫu đầu, mất dấu và mẫu vừa
bắt lại trả `unknown`. Mỗi đoạn viết liên tục cần mã dòng riêng. Quãng trống
trên 300 ms ngắt cả so sánh vận tốc và chuỗi sự kiện khi chấm.
Chọn ngưỡng bằng tập `dev`, khóa ngưỡng trước khi
đo trên tập `test`. Không huấn luyện hoặc nhập mô hình bằng các lệnh này.

Lệnh cuối có thể chấm tệp dự đoán khác cùng định dạng. Ví dụ một dòng dự đoán
với tọa độ ngòi tùy chọn do mô hình độc lập cung cấp.

```jsonl
{"session":"s1","mode":"marker","line":"l01","t_ms":1000,"contact":"down","tip_x_mm":42.6,"tip_y_mm":11.4}
```

Đếm riêng lần chuyển sang chạm và nhấc, ghép một đối một trong ±50 ms cùng
phiên, dòng và đoạn có nhãn. F1 = 2TP / (2TP + FP + FN). Mốc đầu đoạn không
phải sự kiện. Nếu không có sự kiện chuẩn lẫn sự kiện dự đoán, F1 là `null`.
Nếu bỏ sót toàn bộ sự kiện chuẩn, F1 bằng 0. Kiểm tra số sự kiện chuẩn TP + FN
trước khi diễn giải kết quả. Dự đoán thiếu được tính vào `abstentions`. Đọc `accuracy`,
số mẫu và số bỏ trống cùng F1. Sai số vị trí chỉ tính tại mốc chạm có cả ngòi
chuẩn và ngòi dự đoán. So sánh `position.count` với `target_points` để biết
độ phủ. Quy tắc tốc độ không dự đoán tọa độ ngòi.

## Thử mô hình tiếp xúc trên máy tính

Lệnh sau cần danh mục có đủ ba tập `train`, `dev`, `test` khác phiên và ngày
cho chế độ đã chọn. Ví dụ một phiên ở trên chỉ dùng thử phần chuẩn bị và chấm.
Không sao chép một phiên sang ba tập để chạy lệnh. Chạy một lần cho từng chế độ.

```sh
python tools/contact.py captures/sessions.json --mode marker
python tools/contact.py captures/sessions.json --mode masked
```

Mỗi lần chạy so sánh hồi quy logistic với quy tắc tốc độ. Đầu vào là điểm
quan sát, không có tọa độ ngòi hay nội dung chữ. Mô hình dùng vận tốc x, y,
tốc độ tức thời, tốc độ trung bình và tỉ lệ độ dời trên độ dài đường đi trong
cửa sổ 300 ms đến hiện tại. Mất dấu, đổi dòng, đổi phiên hoặc gián đoạn quá
300 ms sẽ bắt đầu lại. Điểm chưa tính được vận tốc trả `unknown`.

Chỉ chuẩn hóa và khớp hệ số trên mẫu có nhãn chạm hoặc nhấc trong `train`.
Hệ số đầu tiên là hệ số chặn. Chọn ngưỡng riêng cho hai cách trên `dev` theo
trung bình F1 chạm và F1 nhấc. Khi bằng nhau, ưu tiên tỉ lệ đúng từng khung.
Cần quan sát cả hai loại chuyển trạng thái trong tập này. Phần `test` trong
JSON là phép đánh giá sau khi cố định ngưỡng. Không quay lại chọn ngưỡng theo
kết quả đó. Tần số lấy mẫu và độ phân giải khác nhau có thể ảnh hưởng tốc độ px/s.

Kết quả là báo cáo thí nghiệm, chưa có kiểm chứng trên phiên thật. Không có
mô hình đóng gói cho Android, dự đoán vị trí ngòi bị che hoặc tự động bật
tiếp xúc trong ứng dụng. Nút giữ thủ công vẫn là đối chứng.

## Kiểm tra công cụ

```sh
python -m unittest discover -s tools -p "test_*.py" -v
node --check tools/recorder.js
```

Các ca tự động chỉ kiểm tra toán học và định dạng trên dữ liệu giả.
