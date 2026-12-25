import { useEffect, useSyncExternalStore } from "react";

/** light | dark | system (theo cài đặt máy) */
export type ThemeChoice = "light" | "dark" | "system";

const KEY = "theme";
const subs = new Set<() => void>();
const media = typeof window !== "undefined" ? window.matchMedia("(prefers-color-scheme: dark)") : null;

function read(): ThemeChoice {
  try {
    const v = localStorage.getItem(KEY);
    return v === "light" || v === "dark" ? v : "system";
  } catch {
    return "system";
  }
}

let choice: ThemeChoice = read();

export function setTheme(next: ThemeChoice) {
  choice = next;
  try {
    if (next === "system") localStorage.removeItem(KEY);
    else localStorage.setItem(KEY, next);
  } catch {
    /* trình duyệt chặn localStorage: chỉ đổi trong phiên này */
  }
  subs.forEach((s) => s());
}

const subscribe = (cb: () => void) => {
  subs.add(cb);
  media?.addEventListener("change", cb);
  return () => {
    subs.delete(cb);
    media?.removeEventListener("change", cb);
  };
};

export function useThemeChoice(): ThemeChoice {
  return useSyncExternalStore(subscribe, () => choice, () => "system");
}

/** true khi đang hiển thị tối (đã tính cả lựa chọn "Tự động") */
export function useIsDark(): boolean {
  const c = useThemeChoice();
  const systemDark = useSyncExternalStore(subscribe, () => !!media?.matches, () => false);
  return c === "dark" || (c === "system" && systemDark);
}

/** Gắn/bỏ class "dark" trên <html>. enabled=false (trang đăng nhập) thì luôn sáng. */
export function useApplyTheme(enabled: boolean) {
  const dark = useIsDark() && enabled;
  useEffect(() => {
    document.documentElement.classList.toggle("dark", dark);
  }, [dark]);
}
