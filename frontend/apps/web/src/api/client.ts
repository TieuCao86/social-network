import {
  attachRefreshInterceptor,
  createApiClient,
  createAxiosApiClient,
  setApiClient,
  createUseAuth,
  createPostHooks,
  createCommentHooks,
  createRelationshipHooks,
  createProfileHooks,
  createNotificationHooks,
  createReportHooks,
  createChatHooks,
  createLibraryHooks,
  wsUrlFrom,
} from "@social/shared";

export const API_URL = import.meta.env.VITE_API_URL ?? "http://localhost:8080";

/** WebSocket ở tên miền riêng (Render) khi có VITE_WS_URL; không thì cùng origin (Docker/nginx) */
export const WS_URL: string =
  import.meta.env.VITE_WS_URL ||
  (API_URL
    ? wsUrlFrom(API_URL)
    : `${window.location.protocol === "https:" ? "wss" : "ws"}://${window.location.host}/ws`);

export const WS_CROSS_ORIGIN = !!import.meta.env.VITE_WS_URL;

const axiosClient = createApiClient(API_URL, { withCredentials: true });

const PUBLIC_PATHS = ["/login", "/register"];

// (1) GẮN TRƯỚC: refresh khi 401
attachRefreshInterceptor(axiosClient, {
  refresh: () => refreshClient.post("/api/auth/refresh").then(() => undefined),
  withLock: (fn) =>
    "locks" in navigator ? navigator.locks.request("auth-refresh", fn) : fn(),
  onSessionExpired: () => {
    if (!PUBLIC_PATHS.includes(window.location.pathname)) {
      window.location.href = "/login";
    }
  },
});

// Instance riêng cho refresh: tạo cũng bằng createApiClient, KHÔNG gắn interceptor
const refreshClient = createApiClient(API_URL, {
  withCredentials: true,
  headers: { "X-Client-Type": "WEB" },
});

axiosClient.interceptors.request.use((config) => {
  config.headers.set("X-Client-Type", "WEB");
  return config;
});

// (1) GẮN TRƯỚC: refresh khi 401
attachRefreshInterceptor(axiosClient, {
  refresh: () => refreshClient.post("/api/auth/refresh").then(() => undefined),
  withLock: (fn) =>
    "locks" in navigator ? navigator.locks.request("auth-refresh", fn) : fn(),
  onSessionExpired: () => {
    if (window.location.pathname !== "/login") window.location.href = "/login";
  },
});

// (2) GẮN SAU: bóc body lỗi cho UI (KHÔNG còn tự redirect 401 ở đây)
axiosClient.interceptors.response.use(
  (res) => res,
  (error) => Promise.reject(error.response?.data || error),
);

export const apiClient = createAxiosApiClient(axiosClient);

export const getWsToken = (): Promise<string | null> =>
  axiosClient
    .get<{ data: string }>("/api/realtime/token")
    .then((res) => res.data.data ?? null)
    .catch(() => null);

setApiClient(apiClient);

export const auth = createUseAuth(apiClient);
export const post = createPostHooks(apiClient);
export const comment = createCommentHooks(apiClient);
export const relationship = createRelationshipHooks(apiClient);
export const profile = createProfileHooks(apiClient);
export const notification = createNotificationHooks(apiClient);
export const report = createReportHooks(apiClient);
export const chat = createChatHooks(apiClient);
export const library = createLibraryHooks(apiClient);