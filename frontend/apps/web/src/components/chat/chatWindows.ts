import { useSyncExternalStore } from "react";

/** Cửa sổ chat nhỏ ở góc dưới phải (giống Messenger trên Facebook) */
export interface DockWindow {
  conversationId: string;
  minimized: boolean;
}

/** Số cửa sổ mở cùng lúc; mở thêm thì cái cũ nhất thu nhỏ thành bong bóng */
const MAX_OPEN = 2;
const MAX_TOTAL = 6;

let windows: DockWindow[] = [];
const subs = new Set<() => void>();
const set = (next: DockWindow[]) => {
  windows = next;
  subs.forEach((s) => s());
};

export function openChatWindow(conversationId: string) {
  const rest = windows.filter((w) => w.conversationId !== conversationId);
  let open = 0;
  const next = [{ conversationId, minimized: false }, ...rest].map((w) => {
    if (w.minimized) return w;
    open += 1;
    return open > MAX_OPEN ? { ...w, minimized: true } : w;
  });
  set(next.slice(0, MAX_TOTAL));
}

export const minimizeChatWindow = (id: string) =>
  set(windows.map((w) => (w.conversationId === id ? { ...w, minimized: true } : w)));

export const closeChatWindow = (id: string) => set(windows.filter((w) => w.conversationId !== id));

export const useChatWindows = () =>
  useSyncExternalStore(
    (cb) => {
      subs.add(cb);
      return () => {
        subs.delete(cb);
      };
    },
    () => windows,
    () => windows,
  );
