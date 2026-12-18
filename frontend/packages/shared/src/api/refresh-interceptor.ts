// api/refresh-interceptor.ts – MỚI
import type { AxiosError, AxiosInstance, InternalAxiosRequestConfig } from "axios";

type RetriableConfig = InternalAxiosRequestConfig & { _retry?: boolean };

export interface RefreshInterceptorOptions {
  /** Gọi /api/auth/refresh. Mobile: tự lưu token mới trong hàm này. */
  refresh: () => Promise<void>;
  /** Refresh thất bại (token hết hạn/bị thu hồi) */
  onSessionExpired: () => void | Promise<void>;
  /** Web: khóa giữa các tab (navigator.locks) */
  withLock?: (fn: () => Promise<void>) => Promise<void>;
}

const SKIP_URLS = ["/api/auth/login", "/api/auth/register", "/api/auth/refresh", "/api/auth/logout"];

export function attachRefreshInterceptor(instance: AxiosInstance, opts: RefreshInterceptorOptions) {
  let inflight: Promise<void> | null = null;

  const refreshOnce = () => {
    if (!inflight) {
      const run = opts.withLock ? () => opts.withLock!(opts.refresh) : opts.refresh;
      inflight = run().finally(() => {
        inflight = null;
      });
    }
    return inflight;            // N request 401 cùng lúc → chờ CHUNG 1 promise
  };

  return instance.interceptors.response.use(
    (res) => res,
    async (error: AxiosError) => {
      const config = error.config as RetriableConfig | undefined;

      if (
        error.response?.status !== 401 ||
        !config ||
        config._retry ||
        SKIP_URLS.some((u) => config.url?.includes(u))
      ) {
        return Promise.reject(error);
      }

      config._retry = true;     // mỗi request chỉ thử lại 1 lần

      try {
        await refreshOnce();
      } catch {
        await opts.onSessionExpired();
        return Promise.reject(error);
      }

      // Gửi lại qua instance → request interceptor chạy lại → mobile tự gắn Bearer mới
      return instance(config);
    },
  );
}