// Kiểm thử tải ConnectHub bằng k6: nhiều người cùng lướt bảng tin, thả cảm xúc, đăng bài.
//
//   k6 run -e USERS=200 social.js
//   k6 run -e USERS=1000 -e DURATION=5m -e BASE_URL=http://localhost:8080 social.js
//
// Cần chạy seed.sql trước (tài khoản lt_00001.. mật khẩu LoadTest@2026)
// và backend phải tắt rate-limit (APP_RATELIMIT_ENABLED=false), xem README.md.
import http from "k6/http";
import { check, sleep, group } from "k6";
import { Trend } from "k6/metrics";

const BASE_URL = __ENV.BASE_URL || "http://localhost:8080";
const USERS = Number(__ENV.USERS || 200);         // số người dùng ảo cùng lúc
const DURATION = __ENV.DURATION || "3m";          // thời gian giữ ở mức cao nhất
const PASSWORD = __ENV.PASSWORD || "LoadTest@2026";
const WRITE_RATIO = Number(__ENV.WRITE_RATIO || 0.05); // tỉ lệ lượt có đăng bài

const feedTime = new Trend("feed_ms", true);
const postTime = new Trend("create_post_ms", true);
const reactTime = new Trend("react_ms", true);

export const options = {
  setupTimeout: "10m",
  scenarios: {
    browse: {
      executor: "ramping-vus",
      startVUs: 0,
      stages: [
        { duration: "1m", target: USERS },   // tăng dần
        { duration: DURATION, target: USERS }, // giữ
        { duration: "30s", target: 0 },      // giảm
      ],
      gracefulRampDown: "10s",
    },
  },
  thresholds: {
    http_req_failed: ["rate<0.01"],          // dưới 1% request lỗi
    feed_ms: ["p(95)<800"],                  // 95% lần tải bảng tin dưới 0,8s
    create_post_ms: ["p(95)<1500"],
  },
};

const userName = (i) => `lt_${String(i).padStart(5, "0")}@loadtest.local`;

/** Đăng nhập trước toàn bộ tài khoản (dạng MOBILE để nhận Bearer token), mỗi lượt 25 người */
export function setup() {
  const tokens = [];
  let firstError = null;
  for (let start = 1; start <= USERS; start += 25) {
    const reqs = [];
    for (let i = start; i < start + 25 && i <= USERS; i++) {
      reqs.push({
        method: "POST",
        url: `${BASE_URL}/api/auth/login`,
        body: JSON.stringify({ phoneOrEmail: userName(i), password: PASSWORD }),
        params: { headers: { "Content-Type": "application/json", "X-Client-Type": "MOBILE" } },
      });
    }
    for (const r of http.batch(reqs)) {
      const token = r.status === 200 ? r.json("data.accessToken") : null;
      if (token) tokens.push(token);
      else if (!firstError) firstError = `HTTP ${r.status}: ${String(r.body).slice(0, 300)}`;
    }
  }
  if (tokens.length === 0) {
    throw new Error(`Không đăng nhập được tài khoản nào. Lỗi đầu tiên: ${firstError}`);
  }
  console.log(`Đã đăng nhập ${tokens.length}/${USERS} tài khoản${firstError ? ` (lỗi đầu tiên: ${firstError})` : ""}`);
  return { tokens };
}

export default function (data) {
  const token = data.tokens[(__VU - 1) % data.tokens.length];
  const params = { headers: { Authorization: `Bearer ${token}`, "Content-Type": "application/json" } };

  let posts = [];
  group("Lướt bảng tin", () => {
    const r = http.get(`${BASE_URL}/api/posts/feed?size=10`, { ...params, tags: { name: "feed" } });
    feedTime.add(r.timings.duration);
    check(r, { "feed 200": (x) => x.status === 200 });
    if (r.status === 200) {
      posts = r.json("data.items") || [];
      const cursor = r.json("data.nextCursor");
      // 40% người kéo xuống trang 2
      if (cursor && Math.random() < 0.4) {
        sleep(1 + Math.random() * 2);
        const r2 = http.get(`${BASE_URL}/api/posts/feed?size=10&cursor=${encodeURIComponent(cursor)}`, { ...params, tags: { name: "feed" } });
        feedTime.add(r2.timings.duration);
        check(r2, { "feed trang 2 200": (x) => x.status === 200 });
      }
    }
  });

  // Các ô đếm trên thanh điều hướng
  http.get(`${BASE_URL}/api/notifications/unread-count`, { ...params, tags: { name: "notify-count" } });
  http.get(`${BASE_URL}/api/chat/unread-count`, { ...params, tags: { name: "chat-count" } });

  // 30%: thả cảm xúc vào một bài trên bảng tin
  if (posts.length > 0 && Math.random() < 0.3) {
    const p = posts[Math.floor(Math.random() * posts.length)];
    const types = ["LIKE", "LOVE", "HAHA"];
    const r = http.post(`${BASE_URL}/api/posts/${p.postId}/reactions`,
      JSON.stringify({ type: types[Math.floor(Math.random() * types.length)] }),
      { ...params, tags: { name: "react" } });
    reactTime.add(r.timings.duration);
    check(r, { "react 2xx": (x) => x.status >= 200 && x.status < 300 });
  }

  // Một số ít đăng bài
  if (Math.random() < WRITE_RATIO) {
    const r = http.post(`${BASE_URL}/api/posts`,
      JSON.stringify({ content: `Load test lúc ${new Date().toISOString()}`, visibility: "PUBLIC" }),
      { ...params, tags: { name: "create-post" } });
    postTime.add(r.timings.duration);
    check(r, { "create post 201": (x) => x.status === 201 });
  }

  sleep(3 + Math.random() * 5); // thời gian người thật đọc bài
}
