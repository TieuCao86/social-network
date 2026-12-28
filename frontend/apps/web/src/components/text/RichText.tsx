import { Fragment, type ReactNode } from "react";
import { Link } from "react-router-dom";

/** @username hoặc http(s)://... */
const TOKEN = /@([A-Za-z0-9_.]{2,50})|(https?:\/\/[^\s<>"]+)/g;
const WORD_BEFORE = /[\p{L}\p{N}_.@]/u;

/**
 * Hiển thị nội dung bài viết / bình luận: @username thành link tới trang cá nhân,
 * địa chỉ web thành link mở tab mới. Còn lại giữ nguyên chữ (React tự chống XSS).
 */
export function RichText({ text }: { text: string }) {
  const out: ReactNode[] = [];
  let last = 0;
  for (const m of text.matchAll(TOKEN)) {
    const start = m.index ?? 0;
    const before = start > 0 ? text[start - 1] : "";
    if (m[1] && before && WORD_BEFORE.test(before)) continue; // a@b.com không phải gắn thẻ

    if (start > last) out.push(text.slice(last, start));
    if (m[1]) {
      const name = m[1].replace(/\.+$/, "");
      const tail = m[1].slice(name.length);
      out.push(
        <Link key={start} to={`/u/${name}`} className="font-semibold text-teal-700 hover:underline" onClick={(e) => e.stopPropagation()}>
          @{name}
        </Link>,
      );
      if (tail) out.push(tail);
    } else if (m[2]) {
      const url = m[2].replace(/[.,!?)]+$/, "");
      const tail = m[2].slice(url.length);
      out.push(
        <a key={start} href={url} target="_blank" rel="noopener noreferrer nofollow" className="text-teal-700 hover:underline break-all">
          {url}
        </a>,
      );
      if (tail) out.push(tail);
    }
    last = start + m[0].length;
  }
  if (last < text.length) out.push(text.slice(last));
  return <>{out.map((n, i) => <Fragment key={i}>{n}</Fragment>)}</>;
}
