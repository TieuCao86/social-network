import { useEffect, useRef, useState } from "react";
import { useNavigate, useParams, useSearchParams } from "react-router-dom";
import { MessageSquare } from "lucide-react";
import { getErrorMessage } from "@social/shared";

import { auth, chat } from "../api/client";
import { ChatThread } from "../components/chat/ChatThread";
import { ConversationList } from "../components/chat/ConversationList";
import { Navbar } from "../components/ui/Navbar";
import { toast } from "../components/ui/toast";

/**
 * /messages               danh sách (mobile) hoặc danh sách + khung trống (desktop)
 * /messages/:conversationId  khung chat
 * /messages?to=<userId>   mở/tạo cuộc trò chuyện với người đó rồi chuyển sang khung chat
 */
export function MessagesPage() {
  const [activeTab, setActiveTab] = useState("");
  const { conversationId } = useParams<{ conversationId: string }>();
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const { data: me } = auth.useMe();
  const open = chat.useOpenConversation();
  const opening = useRef<string | null>(null);

  const to = params.get("to");
  useEffect(() => {
    if (!to || opening.current === to) return;
    opening.current = to;
    open.mutate(to, {
      onSuccess: (c) => navigate(`/messages/${c.conversationId}`, { replace: true }),
      onError: (e) => {
        toast.error(getErrorMessage(e));
        navigate("/messages", { replace: true });
      },
    });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [to]);

  const myId = me?.userId;

  return (
    <div className="flex h-screen flex-col bg-[#f0f2f5]">
      <Navbar activeTab={activeTab} setActiveTab={setActiveTab} />

      <div className="flex min-h-0 flex-1 bg-white md:m-4 md:overflow-hidden md:rounded-xl md:shadow-sm">
        <aside
          className={`w-full border-r border-gray-200 md:block md:w-[340px] md:shrink-0 ${
            conversationId ? "hidden" : "block"
          }`}
        >
          <ConversationList activeId={conversationId} myId={myId} />
        </aside>

        <section className={`min-w-0 flex-1 ${conversationId ? "block" : "hidden md:block"}`}>
          {conversationId && myId ? (
            <ChatThread key={conversationId} conversationId={conversationId} myId={myId} />
          ) : (
            <div className="flex h-full flex-col items-center justify-center gap-3 p-6 text-center">
              <span className="flex h-16 w-16 items-center justify-center rounded-full bg-teal-50 text-teal-600">
                <MessageSquare className="h-8 w-8" />
              </span>
              <p className="text-lg font-semibold text-gray-900">
                {to && open.isPending ? "Đang mở cuộc trò chuyện..." : "Chọn một cuộc trò chuyện"}
              </p>
              <p className="max-w-xs text-sm text-gray-500">
                Hoặc vào trang cá nhân của một người và bấm “Nhắn tin”.
              </p>
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
