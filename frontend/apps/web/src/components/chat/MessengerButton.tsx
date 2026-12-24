import { MessageSquare } from "lucide-react";
import { useLocation, useNavigate } from "react-router-dom";

import { chat } from "../../api/client";

/** Nút Tin nhắn trên Navbar, có số cuộc trò chuyện chưa đọc */
export function MessengerButton() {
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const { data: unread = 0 } = chat.useChatUnreadCount();
  const active = pathname.startsWith("/messages");

  return (
    <button
      type="button"
      onClick={() => navigate("/messages")}
      aria-label={unread > 0 ? `Tin nhắn, ${unread} cuộc trò chuyện chưa đọc` : "Tin nhắn"}
      className={`relative flex h-10 w-10 items-center justify-center rounded-full transition ${
        active ? "bg-teal-100 text-teal-700" : "bg-gray-200 text-gray-800 hover:bg-gray-300"
      }`}
    >
      <MessageSquare className="h-5 w-5" />
      {unread > 0 && (
        <span className="absolute -right-1 -top-1 flex h-[19px] min-w-[19px] items-center justify-center rounded-full bg-red-600 px-1 text-[11px] font-bold text-white ring-2 ring-white">
          {unread > 99 ? "99+" : unread}
        </span>
      )}
    </button>
  );
}
