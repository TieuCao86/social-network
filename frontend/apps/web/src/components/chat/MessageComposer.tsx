import { useEffect, useRef, useState, type KeyboardEvent } from "react";
import { SendHorizontal } from "lucide-react";
import { sendTyping } from "@social/shared";

const MAX_LEN = 2000;
/** Gửi lại typing=true tối đa mỗi ngần này ms khi vẫn đang gõ */
const TYPING_PING = 3000;
/** Ngừng gõ ngần này ms thì báo typing=false */
const TYPING_IDLE = 4000;

export function MessageComposer({ conversationId, onSend, disabled }: {
  conversationId: string;
  onSend: (text: string) => void;
  disabled?: boolean;
}) {
  const [text, setText] = useState("");
  const ref = useRef<HTMLTextAreaElement>(null);
  const lastPing = useRef(0);
  const idleTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  const stopTyping = () => {
    if (idleTimer.current) clearTimeout(idleTimer.current);
    idleTimer.current = null;
    if (lastPing.current) {
      lastPing.current = 0;
      sendTyping(conversationId, false);
    }
  };

  // Đổi cuộc trò chuyện hoặc rời trang: báo ngừng gõ, xoá nháp
  useEffect(() => {
    setText("");
    ref.current?.focus();
    return stopTyping;
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [conversationId]);

  // Tự giãn chiều cao theo nội dung (tối đa ~5 dòng)
  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    el.style.height = "auto";
    el.style.height = `${Math.min(el.scrollHeight, 120)}px`;
  }, [text]);

  const onChange = (v: string) => {
    setText(v.slice(0, MAX_LEN));
    if (!v.trim()) {
      stopTyping();
      return;
    }
    const now = Date.now();
    if (now - lastPing.current > TYPING_PING) {
      lastPing.current = now;
      sendTyping(conversationId, true);
    }
    if (idleTimer.current) clearTimeout(idleTimer.current);
    idleTimer.current = setTimeout(stopTyping, TYPING_IDLE);
  };

  const submit = () => {
    const v = text.trim();
    if (!v || disabled) return;
    onSend(v);
    setText("");
    stopTyping();
  };

  const onKeyDown = (e: KeyboardEvent<HTMLTextAreaElement>) => {
    if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing) {
      e.preventDefault();
      submit();
    }
  };

  return (
    <div className="flex items-end gap-2 border-t border-gray-200 px-3 py-3">
      <textarea
        ref={ref}
        rows={1}
        value={text}
        onChange={(e) => onChange(e.target.value)}
        onKeyDown={onKeyDown}
        onBlur={stopTyping}
        disabled={disabled}
        placeholder={disabled ? "Không thể nhắn tin cho người này" : "Aa"}
        aria-label="Nội dung tin nhắn"
        className="max-h-[120px] flex-1 resize-none rounded-2xl bg-gray-100 px-4 py-2 text-[15px] leading-6 outline-none focus:ring-2 focus:ring-teal-500 disabled:cursor-not-allowed disabled:text-gray-400"
      />
      <button
        type="button"
        onClick={submit}
        disabled={!text.trim() || disabled}
        aria-label="Gửi"
        className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-teal-600 transition hover:bg-teal-50 disabled:text-gray-300 disabled:hover:bg-transparent"
      >
        <SendHorizontal className="h-5 w-5" />
      </button>
    </div>
  );
}
