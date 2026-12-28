import { useEffect, useRef, useState, type KeyboardEvent } from "react";
import { createUserService, getApiClient, type UserSearchResponse } from "@social/shared";

import { Avatar } from "../ui/Avatar";

const VALID_USERNAME = /^[A-Za-z0-9_.]{2,50}$/;

interface Props {
  value: string;
  onValueChange: (v: string) => void;
  multiline?: boolean;
  rows?: number;
  placeholder?: string;
  maxLength?: number;
  disabled?: boolean;
  autoFocus?: boolean;
  className?: string;
  /** Khung bọc (để đặt danh sách gợi ý); mặc định flex-1 */
  wrapperClassName?: string;
  /** Gọi khi không có danh sách gợi ý đang mở (vd. Enter để gửi) */
  onKeyDown?: (e: KeyboardEvent<HTMLInputElement | HTMLTextAreaElement>) => void;
  ariaLabel?: string;
}

/** Ô nhập có gợi ý khi gõ "@": chọn người thì chèn "@username " */
export function MentionInput({
  value, onValueChange, multiline, rows, placeholder, maxLength, disabled, autoFocus,
  className, wrapperClassName = "flex-1", onKeyDown, ariaLabel,
}: Props) {
  const ref = useRef<HTMLInputElement & HTMLTextAreaElement>(null);
  const [query, setQuery] = useState<{ text: string; start: number } | null>(null);
  const [results, setResults] = useState<UserSearchResponse[]>([]);
  const [active, setActive] = useState(0);

  // Tìm "@abc" ngay trước con trỏ
  const detect = (v: string, caret: number) => {
    const upto = v.slice(0, caret);
    const m = /(^|[\s(])@([A-Za-z0-9_.]{1,30})$/.exec(upto);
    setQuery(m ? { text: m[2], start: caret - m[2].length - 1 } : null);
  };

  useEffect(() => {
    if (!query) {
      setResults([]);
      return;
    }
    let cancelled = false;
    const t = setTimeout(async () => {
      try {
        const page = await createUserService(getApiClient()).searchUsers(query.text, 0, 6);
        if (!cancelled) {
          setResults(page.content.filter((u) => VALID_USERNAME.test(u.username)));
          setActive(0);
        }
      } catch {
        if (!cancelled) setResults([]);
      }
    }, 200);
    return () => {
      cancelled = true;
      clearTimeout(t);
    };
  }, [query?.text]);

  const pick = (u: UserSearchResponse) => {
    if (!query) return;
    const el = ref.current;
    const caret = el?.selectionStart ?? value.length;
    const insert = `@${u.username} `;
    const next = value.slice(0, query.start) + insert + value.slice(caret);
    onValueChange(next);
    setQuery(null);
    requestAnimationFrame(() => {
      const pos = query.start + insert.length;
      el?.focus();
      el?.setSelectionRange(pos, pos);
    });
  };

  const open = !!query && results.length > 0;

  const handleKey = (e: KeyboardEvent<HTMLInputElement | HTMLTextAreaElement>) => {
    if (open) {
      if (e.key === "ArrowDown") { e.preventDefault(); setActive((a) => (a + 1) % results.length); return; }
      if (e.key === "ArrowUp") { e.preventDefault(); setActive((a) => (a - 1 + results.length) % results.length); return; }
      if (e.key === "Enter" || e.key === "Tab") { e.preventDefault(); pick(results[active]); return; }
      if (e.key === "Escape") { e.preventDefault(); setQuery(null); return; }
    }
    onKeyDown?.(e);
  };

  const common = {
    ref,
    value,
    placeholder,
    maxLength,
    disabled,
    autoFocus,
    className,
    "aria-label": ariaLabel ?? placeholder,
    "aria-autocomplete": "list" as const,
    "aria-expanded": open,
    onChange: (e: { target: { value: string; selectionStart: number | null } }) => {
      onValueChange(e.target.value);
      detect(e.target.value, e.target.selectionStart ?? e.target.value.length);
    },
    onKeyDown: handleKey,
    onBlur: () => setTimeout(() => setQuery(null), 150),
  };

  return (
    <div className={`relative ${wrapperClassName}`}>
      {multiline ? <textarea rows={rows} {...common} /> : <input type="text" {...common} />}
      {open && (
        <ul role="listbox" className="absolute left-0 top-full z-40 mt-1 w-72 max-w-full overflow-hidden rounded-xl border border-gray-200 bg-white py-1 shadow-xl">
          {results.map((u, i) => (
            <li key={u.userId} role="option" aria-selected={i === active}>
              <button
                type="button"
                onMouseDown={(e) => { e.preventDefault(); pick(u); }}
                onMouseEnter={() => setActive(i)}
                className={`flex w-full items-center gap-2 px-3 py-2 text-left ${i === active ? "bg-gray-100" : ""}`}
              >
                <Avatar path={null} name={u.fullName || u.username} size={28} />
                <span className="min-w-0">
                  <span className="block truncate text-sm font-medium text-gray-900">{u.fullName || u.username}</span>
                  <span className="block truncate text-xs text-gray-500">@{u.username}</span>
                </span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
