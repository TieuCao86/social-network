import { useEffect, useRef, useState, type KeyboardEvent } from "react";
import { ImagePlus, SendHorizontal, X } from "lucide-react";
import { sendTyping } from "@social/shared";

import { toast } from "../ui/toast";

const MAX_LEN = 2000;
const MAX_IMAGE_MB = 10;
/** Gửi lại typing=true tối đa mỗi ngần này ms khi vẫn đang gõ */
const TYPING_PING = 3000;
/** Ngừng gõ ngần này ms thì báo typing=false */
const TYPING_IDLE = 4000;

export function MessageComposer({ conversationId, onSend, disabled }: {
  conversationId: string;
  /** file: ảnh đính kèm (đã chọn, chưa upload) */
  onSend: (text: string, file?: File) => void;
  disabled?: boolean;
}) {
  const [text, setText] = useState("");
  const [file, setFile] = useState<File | null>(null);
  const [preview, setPreview] = useState<string | null>(null);
  const ref = useRef<HTMLTextAreaElement>(null);
  const fileRef = useRef<HTMLInputElement>(null);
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

  const clearFile = () => {
    setFile(null);
    setPreview((old) => {
      if (old) URL.revokeObjectURL(old);
      return null;
    });
    if (fileRef.current) fileRef.current.value = "";
  };

  // Đổi cuộc trò chuyện hoặc rời trang: báo ngừng gõ, xoá nháp
  useEffect(() => {
    setText("");
    clearFile();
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

  const pickFile = (f?: File) => {
    if (!f) return;
    if (!f.type.startsWith("image/")) {
      toast.error("Chỉ gửi được ảnh.");
      return;
    }
    if (f.size > MAX_IMAGE_MB * 1024 * 1024) {
      toast.error(`Ảnh tối đa ${MAX_IMAGE_MB}MB.`);
      return;
    }
    clearFile();
    setFile(f);
    setPreview(URL.createObjectURL(f));
    ref.current?.focus();
  };

  const submit = () => {
    const v = text.trim();
    if ((!v && !file) || disabled) return;
    onSend(v, file ?? undefined);
    setText("");
    // Không revoke preview: tin tạm đang dùng làm ảnh xem trước
    setFile(null);
    setPreview(null);
    if (fileRef.current) fileRef.current.value = "";
    stopTyping();
  };

  const onKeyDown = (e: KeyboardEvent<HTMLTextAreaElement>) => {
    if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing) {
      e.preventDefault();
      submit();
    }
  };

  return (
    <div className="border-t border-gray-200 px-3 py-3">
      {preview && (
        <div className="relative mb-2 inline-block">
          <img src={preview} alt="Ảnh sẽ gửi" className="h-20 w-20 rounded-lg object-cover" />
          <button type="button" onClick={clearFile} aria-label="Bỏ ảnh"
            className="absolute -right-2 -top-2 flex h-6 w-6 items-center justify-center rounded-full bg-gray-800 text-white shadow">
            <X className="h-3.5 w-3.5" />
          </button>
        </div>
      )}
      <div className="flex items-end gap-2">
        <input ref={fileRef} type="file" accept="image/*" className="hidden" onChange={(e) => pickFile(e.target.files?.[0])} />
        <button type="button" onClick={() => fileRef.current?.click()} disabled={disabled} aria-label="Gửi ảnh" title="Gửi ảnh"
          className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-teal-600 transition hover:bg-teal-50 disabled:text-gray-300">
          <ImagePlus className="h-5 w-5" />
        </button>
        <textarea
          ref={ref}
          rows={1}
          value={text}
          onChange={(e) => onChange(e.target.value)}
          onKeyDown={onKeyDown}
          onBlur={stopTyping}
          onPaste={(e) => {
            const img = Array.from(e.clipboardData.files).find((f) => f.type.startsWith("image/"));
            if (img) {
              e.preventDefault();
              pickFile(img);
            }
          }}
          disabled={disabled}
          placeholder={disabled ? "Không thể nhắn tin cho người này" : "Aa"}
          aria-label="Nội dung tin nhắn"
          className="max-h-[120px] min-w-0 flex-1 resize-none rounded-2xl bg-gray-100 px-4 py-2 text-[15px] leading-6 outline-none focus:ring-2 focus:ring-teal-500 disabled:cursor-not-allowed disabled:text-gray-400"
        />
        <button
          type="button"
          onClick={submit}
          disabled={(!text.trim() && !file) || disabled}
          aria-label="Gửi"
          className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-teal-600 transition hover:bg-teal-50 disabled:text-gray-300 disabled:hover:bg-transparent"
        >
          <SendHorizontal className="h-5 w-5" />
        </button>
      </div>
    </div>
  );
}
