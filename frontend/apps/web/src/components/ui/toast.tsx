import { useSyncExternalStore } from "react";
import { CheckCircle2, Info, X, XCircle } from "lucide-react";

// ============================================================
// Store nhỏ, không cần thư viện: gọi toast.success(...) ở bất kỳ đâu
// ============================================================

type Tone = "info" | "success" | "error";
type Item = { id: number; message: string; tone: Tone };

let items: Item[] = [];
let seq = 0;
const listeners = new Set<() => void>();

const emit = () => listeners.forEach((l) => l());

function dismiss(id: number) {
  items = items.filter((t) => t.id !== id);
  emit();
}

function push(message: string, tone: Tone) {
  const id = ++seq;
  // Tối đa 3 cái cùng lúc, cái cũ nhất bị đẩy ra
  items = [...items.slice(-2), { id, message, tone }];
  emit();
  window.setTimeout(() => dismiss(id), tone === "error" ? 6000 : 3500);
}

export const toast = {
  info: (message: string) => push(message, "info"),
  success: (message: string) => push(message, "success"),
  error: (message: string) => push(message, "error"),
  /** Cho các nút chưa làm */
  soon: (feature: string) => push(`${feature}: tính năng sắp có.`, "info"),
};

// ============================================================
// Khung hiển thị: đặt 1 lần trong App
// ============================================================

const ICON = { info: Info, success: CheckCircle2, error: XCircle };
const ICON_COLOR = { info: "text-sky-400", success: "text-teal-400", error: "text-rose-400" };

export function Toaster() {
  const list = useSyncExternalStore(
    (cb) => {
      listeners.add(cb);
      return () => listeners.delete(cb);
    },
    () => items,
  );

  return (
    <div
      aria-live="polite"
      className="pointer-events-none fixed bottom-4 left-4 right-4 z-[100] flex flex-col items-start gap-2 sm:right-auto"
    >
      {list.map((t) => {
        const Icon = ICON[t.tone];
        return (
          <div
            key={t.id}
            role={t.tone === "error" ? "alert" : "status"}
            className="pointer-events-auto flex w-full max-w-sm items-start gap-3 rounded-lg bg-gray-900 px-4 py-3 text-[15px] text-white shadow-lg motion-safe:animate-[toast-in_160ms_ease-out]"
          >
            <Icon className={`mt-0.5 h-5 w-5 shrink-0 ${ICON_COLOR[t.tone]}`} aria-hidden />
            <p className="min-w-0 flex-1 leading-snug">{t.message}</p>
            <button
              type="button"
              onClick={() => dismiss(t.id)}
              aria-label="Đóng thông báo"
              className="-mr-1 rounded p-0.5 text-gray-400 hover:text-white focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-white"
            >
              <X className="h-4 w-4" aria-hidden />
            </button>
          </div>
        );
      })}
    </div>
  );
}