import { useSyncExternalStore } from "react";

import { queryClient } from "../api/queryClient";
import { tokenStorage } from "../api/tokenStorage";

export const ACCESS_TOKEN_KEY = "access_token";
export const REFRESH_TOKEN_KEY = "refresh_token";

/**
 * loading   : đang đọc token khi mở app
 * signedIn  : còn phiên -> vào nhóm (app)
 * signedOut : hết phiên -> về Login
 */
export type SessionStatus = "loading" | "signedIn" | "signedOut";

let status: SessionStatus = "loading";
const listeners = new Set<() => void>();

function setStatus(next: SessionStatus) {
  if (status === next) return;
  status = next;
  listeners.forEach((listener) => listener());
}

let signingOut: Promise<void> | null = null;

export const session = {
  getStatus: () => status,

  subscribe(listener: () => void) {
    listeners.add(listener);
    return () => {
      listeners.delete(listener);
    };
  },

  /**
   * Gọi 1 lần khi app khởi động.
   * Access token chỉ sống 15 phút nên mở app sau vài giờ thường đã hết hạn;
   * miễn còn refresh token là còn phiên — request đầu tiên bị 401,
   * interceptor tự refresh rồi gửi lại.
   */
  async bootstrap() {
    const refresh = await tokenStorage.getItem(REFRESH_TOKEN_KEY);
    const access = await tokenStorage.getItem(ACCESS_TOKEN_KEY);
    setStatus(refresh || access ? "signedIn" : "signedOut");
  },

  /** Sau khi đăng nhập / đăng ký thành công */
  async signIn(accessToken: string, refreshToken: string) {
    await session.saveTokens(accessToken, refreshToken);
    setStatus("signedIn");
  },

  /** Interceptor gọi sau mỗi lần refresh — chỉ lưu token, không đổi status */
  async saveTokens(accessToken: string, refreshToken: string) {
    await tokenStorage.setItem(ACCESS_TOKEN_KEY, accessToken);
    await tokenStorage.setItem(REFRESH_TOKEN_KEY, refreshToken);
  },

  getAccessToken: () => tokenStorage.getItem(ACCESS_TOKEN_KEY),

  getRefreshToken: () => tokenStorage.getItem(REFRESH_TOKEN_KEY),

  /**
   * Xoá token + cache rồi chuyển trạng thái signedOut.
   * Layout (app) thấy signedOut sẽ tự Redirect về /login.
   * Nhiều request 401 cùng lúc chỉ chạy 1 lần.
   */
  signOut() {
    if (!signingOut) {
      signingOut = (async () => {
        await tokenStorage.deleteItem(ACCESS_TOKEN_KEY);
        await tokenStorage.deleteItem(REFRESH_TOKEN_KEY);
        setStatus("signedOut");
        queryClient.clear();
      })().finally(() => {
        signingOut = null;
      });
    }
    return signingOut;
  },
};

export function useSessionStatus() {
  return useSyncExternalStore(
    session.subscribe,
    session.getStatus,
    session.getStatus,
  );
}