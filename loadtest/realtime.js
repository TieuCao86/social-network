// Kiểm thử tải phần realtime: mỗi người dùng ảo giữ 1 kết nối WebSocket (STOMP) như app thật,
// nghe /user/queue/messages và /user/queue/notifications. Người dùng ghép cặp (1-2, 3-4...):
// người số lẻ GỬI tin (kèm "đang nhập..."), người số chẵn chỉ NGHE và đo tin tới sau bao lâu.
// Tách vai như vậy vì trong k6, lúc một người dùng ảo đang chờ request HTTP thì nó không đọc được
// gói WebSocket: nếu một người vừa gửi vừa nhận, độ trễ đo được sẽ bị cộng cả thời gian chờ đó.
//
//   k6 run -e USERS=200 realtime.js
//   k6 run -e USERS=1000 -e DURATION=5m realtime.js
//
// Cần: seed.sql đã chạy, backend tắt rate-limit (APP_RATELIMIT_ENABLED=false). USERS nên là số chẵn.
import http from "k6/http";
import ws from "k6/ws";
import { check, sleep } from "k6";
import { Counter, Rate, Trend } from "k6/metrics";

const BASE_URL = __ENV.BASE_URL || "http://localhost:8080";
const WS_URL = __ENV.WS_URL || BASE_URL.replace(/^http/, "ws") + "/ws";
const USERS = Number(__ENV.USERS || 200);
const DURATION = __ENV.DURATION || "3m";
const PASSWORD = __ENV.PASSWORD || "LoadTest@2026";
const MSG_EVERY = Number(__ENV.MSG_EVERY || 5);       // giây giữa 2 tin nhắn của 1 người gửi (trung bình)
const SESSION = Number(__ENV.SESSION || 60);          // giây giữ 1 kết nối trước khi kết nối lại

const deliveryMs = new Trend("ws_delivery_ms", true); // gửi → người kia nhận qua WebSocket
const sendMs = new Trend("chat_send_ms", true);       // thời gian request gửi tin
const connectOk = new Rate("ws_connect_ok");
const received = new Counter("ws_messages_received");
const notifications = new Counter("ws_notifications_received");
const sent = new Counter("chat_messages_sent");

export const options = {
  setupTimeout: "15m",
  scenarios: {
    realtime: {
      executor: "ramping-vus",
      startVUs: 0,
      stages: [
        { duration: "1m", target: USERS },
        { duration: DURATION, target: USERS },
        { duration: "30s", target: 0 },
      ],
      gracefulRampDown: "70s",
    },
  },
  thresholds: {
    ws_connect_ok: ["rate>0.99"],
    ws_delivery_ms: ["p(95)<500"],
    chat_send_ms: ["p(95)<800"],
    http_req_failed: ["rate<0.01"],
  },
};

const email = (i) => `lt_${String(i).padStart(5, "0")}@loadtest.local`;
const json = { headers: { "Content-Type": "application/json", "X-Client-Type": "MOBILE" } };

/** Đăng nhập USERS tài khoản, rồi mở sẵn 1 cuộc trò chuyện cho từng cặp (0-1, 2-3, ...) */
export function setup() {
  const users = [];
  let firstError = null;
  for (let start = 1; start <= USERS; start += 25) {
    const reqs = [];
    for (let i = start; i < start + 25 && i <= USERS; i++) {
      reqs.push({ method: "POST", url: `${BASE_URL}/api/auth/login`,
        body: JSON.stringify({ phoneOrEmail: email(i), password: PASSWORD }), params: json });
    }
    for (const r of http.batch(reqs)) {
      if (r.status === 200) users.push({ token: r.json("data.accessToken"), userId: r.json("data.userId") });
      else if (!firstError) firstError = `HTTP ${r.status}: ${String(r.body).slice(0, 300)}`;
    }
  }
  if (users.length < 2) throw new Error(`Không đăng nhập đủ tài khoản. Lỗi đầu tiên: ${firstError}`);

  const conversations = [];
  for (let start = 0; start + 1 < users.length; start += 50) {
    const reqs = [];
    for (let i = start; i < start + 50 && i + 1 < users.length; i += 2) {
      reqs.push({ method: "POST", url: `${BASE_URL}/api/chat/conversations`,
        body: JSON.stringify({ userId: users[i + 1].userId }),
        params: { headers: { ...json.headers, Authorization: `Bearer ${users[i].token}` } } });
    }
    for (const r of http.batch(reqs)) {
      conversations.push(r.status === 200 ? r.json("data.conversationId") : null);
      if (r.status !== 200 && !firstError) firstError = `mở chat HTTP ${r.status}: ${String(r.body).slice(0, 300)}`;
    }
  }
  const ok = conversations.filter(Boolean).length;
  console.log(`Đăng nhập ${users.length}/${USERS}, mở ${ok}/${Math.floor(users.length / 2)} cuộc trò chuyện`
    + (firstError ? ` (lỗi đầu tiên: ${firstError})` : ""));
  return { users, conversations };
}

/** Một frame STOMP 1.2 */
function frame(command, headers, body = "") {
  // Không có header thì không được thêm dòng trống thừa: server sẽ hiểu nhầm thành nội dung
  const head = [command, ...Object.entries(headers).map(([k, v]) => `${k}:${v}`)].join("\n");
  return `${head}\n\n${body}\u0000`;
}

/** Tách các frame trong 1 gói (server có thể gửi nhiều frame một lúc) */
function parseFrames(data) {
  return String(data).split("\u0000").map((raw) => raw.replace(/^\n+/, "")).filter(Boolean).map((raw) => {
    const sep = raw.indexOf("\n\n");
    const head = sep >= 0 ? raw.slice(0, sep) : raw;
    const body = sep >= 0 ? raw.slice(sep + 2) : "";
    const [command, ...hs] = head.split("\n");
    const headers = {};
    for (const h of hs) {
      const i = h.indexOf(":");
      if (i > 0) headers[h.slice(0, i)] = h.slice(i + 1);
    }
    return { command, headers, body };
  });
}

export default function (data) {
  const idx = (__VU - 1) % data.users.length;
  const me = data.users[idx];
  const conversationId = data.conversations[Math.floor(idx / 2)];
  if (!me || !conversationId) {
    sleep(5);
    return;
  }
  const auth = { headers: { ...json.headers, Authorization: `Bearer ${me.token}` } };
  const isSender = idx % 2 === 0;   // người đầu của cặp (lt_00001, lt_00003...) gửi, người sau nhận
  let connected = false;

  const res = ws.connect(WS_URL, {}, (socket) => {
    socket.on("open", () => {
      socket.send(frame("CONNECT", {
        "accept-version": "1.2", host: "localhost", "heart-beat": "0,0",
        Authorization: `Bearer ${me.token}`,
      }));
    });

    socket.on("message", (data) => {
      for (const f of parseFrames(data)) {
        if (f.command === "CONNECTED") {
          connected = true;
          socket.send(frame("SUBSCRIBE", { id: "m", destination: "/user/queue/messages" }));
          socket.send(frame("SUBSCRIBE", { id: "n", destination: "/user/queue/notifications" }));
        } else if (f.command === "MESSAGE") {
          if ((f.headers.destination || "").endsWith("/notifications")) {
            notifications.add(1);
            continue;
          }
          let payload;
          try { payload = JSON.parse(f.body); } catch (e) { continue; }
          received.add(1);
          const m = payload.message;
          // Chỉ đo tin của người kia gửi cho mình; nội dung dạng "lt:<thời điểm gửi>"
          if (!isSender && payload.type === "MESSAGE" && m && m.senderId !== me.userId && /^lt:\d+$/.test(m.content || "")) {
            deliveryMs.add(Date.now() - Number(m.content.slice(3)));
          }
        } else if (f.command === "ERROR") {
          console.warn(`STOMP ERROR: ${f.headers.message || f.body}`);
          socket.close();
        }
      }
    });

    // Gửi tin định kỳ (lệch ngẫu nhiên để không dồn cùng lúc), kèm "đang nhập..." trước đó
    const tick = () => {
      if (!connected) return;
      socket.send(frame("SEND", { destination: "/app/chat.typing", "content-type": "application/json" },
        JSON.stringify({ conversationId, typing: true })));
      const r = http.post(`${BASE_URL}/api/chat/conversations/${conversationId}/messages`,
        JSON.stringify({ content: `lt:${Date.now()}` }), { ...auth, tags: { name: "chat-send" } });
      sendMs.add(r.timings.duration);
      check(r, { "gửi tin 200": (x) => x.status === 200 });
      if (r.status === 200) sent.add(1);
    };
    const schedule = () => socket.setTimeout(() => { tick(); schedule(); }, (MSG_EVERY * (0.5 + Math.random())) * 1000);
    if (isSender) {
      schedule();
      // Thỉnh thoảng đánh dấu đã đọc, giống người dùng mở khung chat
      socket.setInterval(() => {
        if (connected) http.post(`${BASE_URL}/api/chat/conversations/${conversationId}/read`, null, { ...auth, tags: { name: "chat-read" } });
      }, 20000);
    }

    socket.setTimeout(() => {
      socket.send(frame("DISCONNECT", {}));
      socket.close();
    }, SESSION * 1000);
  });

  connectOk.add(res && res.status === 101 && connected);
  check(res, { "ws 101": (r) => r && r.status === 101 });
  sleep(1);
}
