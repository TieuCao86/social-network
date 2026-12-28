import { Fragment, useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import { ArrowLeft, Maximize2, Minus, MoreHorizontal, Undo2, X } from "lucide-react";
import {
  getErrorMessage,
  isPendingMessage,
  markConversationOpen,
  useInfiniteScroll,
  usePeerTyping,
  type ChatMessageResponse,
} from "@social/shared";

import { chat } from "../../api/client";
import { Avatar } from "../ui/Avatar";
import { toast } from "../ui/toast";
import { MessageComposer } from "./MessageComposer";
import { compressImage } from "../../utils/compressImage";
import { presenceLabel, PresenceDot } from "./presence";

/** Hai tin cùng người gửi cách nhau dưới mức này thì gộp thành 1 cụm bong bóng */
const GROUP_GAP = 5 * 60_000;
/** Cách nhau hơn mức này thì chèn mốc thời gian */
const TIME_GAP = 15 * 60_000;

const ms = (iso: string) => new Date(iso).getTime();

function timeLabel(iso: string) {
  const d = new Date(iso);
  const now = new Date();
  const hm = d.toLocaleTimeString("vi-VN", { hour: "2-digit", minute: "2-digit" });
  if (d.toDateString() === now.toDateString()) return hm;
  const yesterday = new Date(now);
  yesterday.setDate(now.getDate() - 1);
  if (d.toDateString() === yesterday.toDateString()) return `${hm} hôm qua`;
  return `${hm}, ${d.toLocaleDateString("vi-VN")}`;
}

function TypingBubble() {
  return (
    <div className="flex items-center gap-1 rounded-2xl bg-gray-100 px-4 py-3" aria-label="đang nhập">
      {[0, 1, 2].map((i) => (
        <span
          key={i}
          className="h-2 w-2 rounded-full bg-gray-400 motion-safe:animate-bounce"
          style={{ animationDelay: `${i * 150}ms` }}
        />
      ))}
    </div>
  );
}

export function ChatThread({ conversationId, myId, variant = "page", onClose, onMinimize }: {
  conversationId: string;
  myId: string;
  /** "dock": cửa sổ chat nhỏ góc dưới phải (có nút thu nhỏ / đóng) */
  variant?: "page" | "dock";
  onClose?: () => void;
  onMinimize?: () => void;
}) {
  const dock = variant === "dock";
  const conv = chat.useConversation(conversationId);
  const q = chat.useMessages(conversationId);
  const send = chat.useSendMessage(conversationId, myId);
  const recall = chat.useRecallMessage(conversationId);
  const [menuFor, setMenuFor] = useState<string | null>(null);
  const markRead = chat.useMarkRead();
  const typing = usePeerTyping(conversationId);
  const lastMarked = useRef<string | null>(null);

  const loadOlderRef = useInfiniteScroll({
    hasNextPage: !!q.hasNextPage,
    isFetchingNextPage: q.isFetchingNextPage,
    fetchNextPage: q.fetchNextPage,
  });

  // Đánh dấu đang mở: tin đến ở đây không tăng số chưa đọc
  useEffect(() => {
    lastMarked.current = null;
    return markConversationOpen(conversationId);
  }, [conversationId]);

  const msgs = q.data?.pages.flatMap((p) => p.items) ?? []; // mới nhất trước
  const newest = msgs[0];
  const peer = conv.data?.peer;
  const { data: presenceList } = chat.usePresence(peer ? [peer.userId] : []);
  const presence = presenceList?.[0];
  const name = peer?.fullName || peer?.username || "Người dùng";

  // Có tin mới của người kia khi đang xem → báo "đã xem"
  useEffect(() => {
    const tryMark = () => {
      if (!newest || isPendingMessage(newest) || newest.senderId === myId) return;
      if (document.visibilityState !== "visible" || lastMarked.current === newest.messageId) return;
      lastMarked.current = newest.messageId;
      markRead.mutate(conversationId);
    };
    tryMark();
    document.addEventListener("visibilitychange", tryMark);
    return () => document.removeEventListener("visibilitychange", tryMark);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [conversationId, newest?.messageId, myId]);

  const onSend = async (content: string, file?: File) => {
    const tempId = `temp-${Date.now()}-${Math.random().toString(36).slice(2)}`;
    const upload = file ? await compressImage(file, { maxSide: 1600 }) : undefined;
    send.mutate(
      { content, tempId, file: upload, previewUrl: file ? URL.createObjectURL(file) : undefined },
      { onError: (e) => toast.error(getErrorMessage(e)) },
    );
  };

  const onRecall = (messageId: string) => {
    setMenuFor(null);
    if (!confirm("Thu hồi tin nhắn này? Cả hai bên sẽ không xem được nội dung nữa.")) return;
    recall.mutate(messageId, { onError: (e) => toast.error(getErrorMessage(e)) });
  };

  // Tin mới nhất của mình → dòng trạng thái Đang gửi / Đã gửi / Đã xem
  const myLatest = msgs.find((m) => m.senderId === myId);
  const peerReadAt = conv.data?.peerReadAt;
  const status = (m: ChatMessageResponse) => {
    if (isPendingMessage(m)) return "Đang gửi…";
    if (peerReadAt && ms(peerReadAt) >= ms(m.createdAt)) return "Đã xem";
    return "Đã gửi";
  };

  if (conv.isError) {
    return (
      <div className="flex h-full flex-col items-center justify-center gap-2 p-6 text-center">
        <p className="font-semibold text-gray-800">Không mở được cuộc trò chuyện này.</p>
        <Link to="/messages" className="text-sm font-semibold text-teal-700 hover:underline">Về danh sách tin nhắn</Link>
      </div>
    );
  }

  return (
    <div className="flex h-full flex-col">
      {/* Đầu khung chat */}
      <div className={`flex items-center gap-3 border-b border-gray-200 ${dock ? "px-2 py-1.5 shadow-sm" : "px-3 py-2"}`}>
        {!dock && (
          <Link to="/messages" className="rounded-full p-2 text-gray-600 hover:bg-gray-100 md:hidden" aria-label="Quay lại danh sách">
            <ArrowLeft className="h-5 w-5" />
          </Link>
        )}
        {peer ? (
          <Link to={`/profile/${peer.userId}`} className="flex min-w-0 items-center gap-3 rounded-lg px-1 py-1 hover:bg-gray-100">
            <span className="relative shrink-0">
              <Avatar path={peer.avatarUrl} name={name} size={dock ? 32 : 40} />
              <PresenceDot online={presence?.online} size={dock ? 10 : 12} />
            </span>
            <div className="min-w-0">
              <p className="truncate font-semibold text-gray-900">{name}</p>
              <p className="h-4 truncate text-xs text-gray-500">
                {typing ? <span className="text-teal-700">đang nhập...</span> : presenceLabel(presence) ?? ""}
              </p>
            </div>
          </Link>
        ) : (
          <div className="h-10 w-40 animate-pulse rounded bg-gray-100" />
        )}
        {dock && (
          <div className="ml-auto flex shrink-0 items-center text-teal-700">
            <Link to={`/messages/${conversationId}`} onClick={onClose} aria-label="Mở trong trang Tin nhắn" title="Mở rộng" className="rounded-full p-1.5 hover:bg-gray-100">
              <Maximize2 className="h-4 w-4" />
            </Link>
            <button type="button" onClick={onMinimize} aria-label="Thu nhỏ" title="Thu nhỏ" className="rounded-full p-1.5 hover:bg-gray-100">
              <Minus className="h-5 w-5" />
            </button>
            <button type="button" onClick={onClose} aria-label="Đóng" title="Đóng" className="rounded-full p-1.5 hover:bg-gray-100">
              <X className="h-5 w-5" />
            </button>
          </div>
        )}
      </div>

      {/* Tin nhắn: flex-col-reverse để luôn bám đáy, tin mới nhất là phần tử đầu */}
      <div className="flex flex-1 flex-col-reverse gap-0.5 overflow-y-auto px-3 py-3" aria-live="polite">
        {typing && (
          <div className="mt-1 flex items-end gap-2">
            <Avatar path={peer?.avatarUrl} name={name} size={28} />
            <TypingBubble />
          </div>
        )}

        {msgs.map((m, i) => {
          const mine = m.senderId === myId;
          const older = msgs[i + 1];
          const newer = msgs[i - 1];
          const joinOlder = older && older.senderId === m.senderId && ms(m.createdAt) - ms(older.createdAt) < GROUP_GAP;
          const joinNewer = newer && newer.senderId === m.senderId && ms(newer.createdAt) - ms(m.createdAt) < GROUP_GAP;
          const showTime = !older || ms(m.createdAt) - ms(older.createdAt) > TIME_GAP;

          // Bo góc như Messenger: góc phía cạnh người gửi nhỏ lại khi nối với tin liền kề
          const corners = mine
            ? `${joinOlder ? "rounded-tr-md" : ""} ${joinNewer ? "rounded-br-md" : ""}`
            : `${joinOlder ? "rounded-tl-md" : ""} ${joinNewer ? "rounded-bl-md" : ""}`;

          return (
            <Fragment key={m.messageId}>
              <div className={`flex flex-col ${mine ? "items-end" : "items-start"} ${joinOlder ? "" : "mt-2"}`}>
                <div className={`group/msg flex ${dock ? "max-w-[85%]" : "max-w-[75%]"} items-end gap-2 ${mine ? "flex-row-reverse" : ""}`}>
                  {!mine && (
                    <div className="w-7 shrink-0">
                      {!joinNewer && <Avatar path={peer?.avatarUrl} name={name} size={28} />}
                    </div>
                  )}
                  {m.recalled ? (
                    <p title={timeLabel(m.createdAt)}
                      className={`rounded-2xl border border-gray-300 px-3 py-2 text-[14px] italic text-gray-500 ${corners}`}>
                      {mine ? "Bạn đã thu hồi một tin nhắn" : "Tin nhắn đã được thu hồi"}
                    </p>
                  ) : (
                    <div className={`flex min-w-0 flex-col gap-1 ${mine ? "items-end" : "items-start"} ${isPendingMessage(m) ? "opacity-60" : ""}`}>
                      {m.imageUrl && (
                        <a href={m.imageUrl} target="_blank" rel="noopener noreferrer" title={timeLabel(m.createdAt)}>
                          <img src={m.imageUrl} alt="Ảnh" loading="lazy"
                            className={`max-h-72 rounded-2xl object-cover ${dock ? "max-w-[200px]" : "max-w-[260px]"} ${corners}`} />
                        </a>
                      )}
                      {m.content && (
                        <p
                          title={timeLabel(m.createdAt)}
                          className={`whitespace-pre-wrap break-words rounded-2xl px-3 py-2 text-[15px] leading-5 ${corners} ${
                            mine ? "bg-teal-600 text-white" : "bg-gray-100 text-gray-900"
                          }`}
                        >
                          {m.content}
                        </p>
                      )}
                    </div>
                  )}
                  {mine && !m.recalled && !isPendingMessage(m) && (
                    <div className="relative self-center">
                      <button type="button" onClick={() => setMenuFor(menuFor === m.messageId ? null : m.messageId)}
                        aria-label="Tuỳ chọn tin nhắn"
                        className={`rounded-full p-1 text-gray-400 hover:bg-gray-100 hover:text-gray-600 ${menuFor === m.messageId ? "" : "opacity-0 group-hover/msg:opacity-100 focus:opacity-100"}`}>
                        <MoreHorizontal className="h-4 w-4" />
                      </button>
                      {menuFor === m.messageId && (
                        <div className="absolute right-0 top-7 z-20 w-36 rounded-lg border border-gray-200 bg-white p-1 shadow-lg">
                          <button type="button" onClick={() => onRecall(m.messageId)}
                            className="flex w-full items-center gap-2 rounded-md px-3 py-2 text-sm text-gray-800 hover:bg-gray-100">
                            <Undo2 className="h-4 w-4" /> Thu hồi
                          </button>
                        </div>
                      )}
                    </div>
                  )}
                </div>
                {m === myLatest && <span className="mt-0.5 px-1 text-[11px] text-gray-500">{status(m)}</span>}
              </div>
              {showTime && (
                <p className="py-2 text-center text-[11px] font-medium text-gray-500">{timeLabel(m.createdAt)}</p>
              )}
            </Fragment>
          );
        })}

        {q.isLoading && <p className="py-6 text-center text-sm text-gray-500">Đang tải tin nhắn...</p>}

        {!q.isLoading && msgs.length === 0 && peer && (
          <div className="flex flex-col items-center gap-2 py-10 text-center">
            <Avatar path={peer.avatarUrl} name={name} size={72} />
            <p className="font-semibold text-gray-900">{name}</p>
            <p className="text-sm text-gray-500">Hãy gửi lời chào đầu tiên.</p>
          </div>
        )}

        <div ref={loadOlderRef} className="h-2 shrink-0" />
        {q.isFetchingNextPage && <p className="py-2 text-center text-xs text-gray-500">Đang tải tin cũ hơn...</p>}
      </div>

      <MessageComposer conversationId={conversationId} onSend={onSend} />
    </div>
  );
}
