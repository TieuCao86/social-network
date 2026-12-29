# Kiểm thử tải (load test) ConnectHub

Giả lập vài trăm đến vài nghìn người cùng lướt bảng tin, thả cảm xúc và đăng bài, để xem backend chịu được tới đâu.

## Không chạy vào bản thật trên Render + Neon

- Render gói free chỉ có 0,1 CPU, vài chục người dùng ảo là nó đã quá tải rồi. Kết quả đo được chỉ cho thấy giới hạn của gói free, không nói gì về code của bạn.
- Gói free của Neon tính theo giờ compute. Bắn tải liên tục vài phút sẽ ăn mất quota của cả tháng.
- Dữ liệu test (2000 tài khoản, 6000 bài) sẽ lẫn vào dữ liệu thật.

Nên chạy trên máy của bạn: backend chạy local và Postgres chạy bằng docker. Nếu sau này có môi trường staging riêng thì chạy trên đó.

## 1. Cài k6

```
winget install k6 --source winget
```
(hoặc `choco install k6`). Kiểm tra lại bằng `k6 version`.

## 2. Tạo dữ liệu test

Mở psql (hoặc DBeaver / pgAdmin) và chạy file `seed.sql` trên **DB local**:
```
psql -h localhost -U <user> -d <db> -f loadtest/seed.sql
```
Lệnh này tạo 2000 tài khoản, từ `lt_00001@loadtest.local` đến `lt_02000@loadtest.local`, mật khẩu chung là `LoadTest@2026`. Tất cả đã được đánh dấu xác minh email. Mỗi người có 3 bài viết và theo dõi 20 người khác.

## 3. Chạy backend với rate-limit tắt

Backend giới hạn 10 lần đăng nhập mỗi phút cho một IP, nên khi cả nghìn tài khoản cùng đăng nhập từ máy bạn sẽ bị chặn. Tắt giới hạn này **chỉ cho lần test**:

PowerShell:
```
$env:APP_RATELIMIT_ENABLED="false"
.\mvnw spring-boot:run
```

## 4. Chạy test

```
k6 run -e USERS=100 loadtest/social.js
k6 run -e USERS=500 loadtest/social.js
k6 run -e USERS=1000 -e DURATION=5m loadtest/social.js
```

Các tham số:
| Tham số | Mặc định | Ý nghĩa |
|---|---|---|
| `USERS` | 200 | số người dùng ảo hoạt động cùng lúc (tối đa 2000, bằng số tài khoản đã seed) |
| `DURATION` | 3m | thời gian giữ ở mức cao nhất (thêm 1 phút tăng dần và 30 giây giảm dần) |
| `BASE_URL` | http://localhost:8080 | địa chỉ backend |
| `WRITE_RATIO` | 0.05 | tỉ lệ lượt có đăng bài |

Access token sống 15 phút, nên tổng thời gian một lần chạy phải dưới 15 phút.

Mỗi người dùng ảo làm lặp lại các việc sau: tải bảng tin (40% kéo thêm trang 2), xem số thông báo và số tin nhắn chưa đọc, 30% thả cảm xúc, 5% đăng bài, rồi nghỉ 3–8 giây như người thật đang đọc. Vì vậy 1000 người dùng ảo tạo ra khoảng 200–300 request mỗi giây.

## 5. Đọc kết quả

Cuối lần chạy, k6 in ra:
- `http_req_failed`: tỉ lệ request lỗi, nên dưới 1%.
- `feed_ms` p(95): 95% lần tải bảng tin xong trong bao lâu, mục tiêu dưới 800ms.
- `http_reqs`: tổng số request và số request mỗi giây.

Dòng có dấu ✓ là đạt ngưỡng, dấu ✗ là vượt ngưỡng.

Trong lúc chạy, mở thêm **Trang quản trị → Hiệu năng** để xem RAM, kết nối DB đang chờ (`dbPending`) và endpoint nào chậm nhất. Nếu `dbPending` > 0 kéo dài thì nghẽn ở DB (pool chỉ có 10 kết nối). Nếu RAM chạm trần thì nghẽn ở bộ nhớ.

Cách làm hợp lý là tăng dần 100 → 300 → 500 → 1000 người. Mức đầu tiên mà p95 tăng vọt hoặc bắt đầu có lỗi chính là giới hạn hiện tại.

## 6. Test phần realtime (WebSocket + nhắn tin)

`social.js` chỉ gọi REST API. `realtime.js` giả lập người đang mở app:

- Mỗi người dùng ảo giữ một kết nối WebSocket (STOMP) tới `/ws`, giống app mobile (gửi `Authorization: Bearer ...` trong frame CONNECT).
- Người dùng ảo nghe `/user/queue/messages` và `/user/queue/notifications`.
- Người dùng ảo được ghép cặp (1–2, 3–4, ...). Người đầu cặp khoảng 5 giây nhắn một tin, trước đó gửi "đang nhập...", cứ 20 giây đánh dấu đã đọc. Người sau chỉ nghe và đo tin tới sau bao lâu. Tách vai vì trong k6, lúc đang chờ request HTTP thì người dùng ảo không đọc được gói WebSocket, đo sẽ bị sai.
- Sau mỗi 60 giây, người dùng ảo ngắt kết nối rồi kết nối lại.

```
k6 run -e USERS=200 loadtest/realtime.js
k6 run -e USERS=1000 loadtest/realtime.js
```

| Tham số | Mặc định | Ý nghĩa |
|---|---|---|
| `USERS` | 200 | số người cùng online (nên là số chẵn) |
| `MSG_EVERY` | 5 | trung bình bao nhiêu giây một người gửi 1 tin (chỉ nửa số người gửi) |
| `SESSION` | 60 | giữ kết nối bao nhiêu giây rồi kết nối lại |
| `DURATION` | 3m | thời gian giữ ở mức cao nhất |

Các chỉ số cần xem:

- `ws_connect_ok`: tỉ lệ kết nối và xác thực WebSocket thành công, phải trên 99%.
- `ws_delivery_ms`: thời gian từ lúc gửi tin đến lúc người kia nhận được qua WebSocket. Chỉ số này là thứ người dùng cảm nhận được, mục tiêu p95 dưới 500ms.
- `chat_send_ms`: thời gian request gửi tin.
- `ws_messages_received` / `chat_messages_sent`: mỗi tin được đẩy cho cả người gửi lẫn người nhận, nên số nhận được thường gấp khoảng 2 lần số gửi đi (cộng thêm gói "đang nhập..." và "đã xem"). Nếu thấp hơn hẳn thì là đang mất tin.

Nên chạy `realtime.js` riêng trước. Chạy `social.js` và `realtime.js` cùng lúc (hai cửa sổ cmd) thì backend, Postgres và hai tiến trình k6 cùng tranh CPU của một máy, nên kết quả chủ yếu đo giới hạn của chính cái máy đó. Hai script dùng chung tài khoản từ `lt_00001`, việc này không gây lỗi.

Trang **Hiệu năng → Người dùng hoạt động và kết nối realtime** sẽ hiện số kết nối WebSocket đang mở.

## 7. Dọn dữ liệu

Chạy `cleanup.sql` để xoá toàn bộ tài khoản `lt_*` cùng bài viết, cảm xúc, follow và thông báo của chúng. Cuộc trò chuyện và tin nhắn test nằm ở schema `chat`, `cleanup.sql` cũng xoá chúng.
