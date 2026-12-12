import { useSyncExternalStore } from "react";

import { queryClient } from "../api/queryClient";
import { tokenStorage } from "../api/tokenStorage";

export const ACCESS_TOKEN_KEY = "access_token";

/**
 * loading   : đang đọc token khi mở app
 * signedIn  : có token -> vào nhóm (app)
 * signedOut : không có token -> về Login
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

  /** Gọi 1 lần khi app khởi động */
  async bootstrap() {
    const token = await tokenStorage.getItem(ACCESS_TOKEN_KEY);
    setStatus(token ? "signedIn" : "signedOut");
  },

  async signIn(accessToken: string) {
    await tokenStorage.setItem(ACCESS_TOKEN_KEY, accessToken);
    setStatus("signedIn");
  },

  /**
   * Xoá token + cache rồi chuyển trạng thái signedOut.
   * Layout (app) thấy signedOut sẽ tự Redirect về /login.
   * Nhiều request 401 cùng lúc chỉ chạy 1 lần.
   */
  signOut() {
    if (!signingOut) {
      signingOut = (async () => {
        await tokenStorage.deleteItem(ACCESS_TOKEN_KEY);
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
