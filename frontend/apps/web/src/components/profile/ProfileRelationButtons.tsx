import { useEffect, useRef, useState, type ReactNode } from "react";
import {
  Ban,
  ChevronDown,
  MessageCircle,
  MoreHorizontal,
  Rss,
  UserCheck,
  UserPlus,
  UserX,
  Flag,
  type LucideIcon,
} from "lucide-react";
import { getErrorMessage } from "@social/shared";
import { useNavigate } from "react-router-dom";

import { chat, relationship } from "../../api/client";
import { openChatWindow } from "../chat/chatWindows";
import { toast } from "../ui/toast";
import { ReportDialog } from "../report/ReportDialog";

const BTN =
  "flex items-center gap-2 rounded-md px-4 py-2 text-sm font-semibold transition disabled:opacity-50";
const PRIMARY = `${BTN} bg-teal-600 text-white hover:bg-teal-700`;
const GRAY = `${BTN} bg-gray-200 text-gray-800 hover:bg-gray-300`;
const onError = { onError: (e: unknown) => toast.error(getErrorMessage(e)) };

type Item = {
  label: string;
  icon: LucideIcon;
  onClick: () => void;
  danger?: boolean;
};

function Dropdown({
  trigger,
  className,
  items,
  disabled,
}: {
  trigger: ReactNode;
  className: string;
  items: Item[];
  disabled?: boolean;
}) {
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const close = (e: MouseEvent) => {
      if (!ref.current?.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener("mousedown", close);
    return () => document.removeEventListener("mousedown", close);
  }, [open]);

  return (
    <div className="relative" ref={ref}>
      <button
        type="button"
        disabled={disabled}
        className={className}
        onClick={() => setOpen((o) => !o)}
      >
        {trigger}
      </button>
      {open && (
        <div className="absolute right-0 top-full z-40 mt-1 w-56 rounded-lg border border-gray-100 bg-white p-1.5 shadow-xl">
          {items.map(({ label, icon: Icon, onClick, danger }) => (
            <button
              key={label}
              type="button"
              onClick={() => {
                setOpen(false);
                onClick();
              }}
              className={`flex w-full items-center gap-3 rounded-md px-3 py-2 text-left text-sm hover:bg-gray-100 ${
                danger ? "text-red-600" : "text-gray-800"
              }`}
            >
              <Icon className="h-4 w-4" />
              {label}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}

export function ProfileRelationButtons({
  userId,
  name,
}: {
  userId: string;
  name: string;
}) {
  const navigate = useNavigate();
  const openConversation = chat.useOpenConversation();

  // Máy tính: mở cửa sổ chat nhỏ như Messenger; điện thoại: sang trang Tin nhắn
  const startChat = () => {
    if (!window.matchMedia("(min-width: 768px)").matches) {
      navigate(`/messages?to=${userId}`);
      return;
    }
    openConversation.mutate(userId, {
      onSuccess: (c) => openChatWindow(c.conversationId),
      onError: (e) => toast.error(getErrorMessage(e)),
    });
  };
  const { data: r, isLoading } = relationship.useRelationship(userId);
  const a = relationship.useRelationshipActions();
  const busy = Object.values(a).some((m) => m.isPending);
  const [reporting, setReporting] = useState(false);

  if (isLoading || !r)
    return <div className="h-9 w-64 animate-pulse rounded-md bg-gray-200" />;

  if (r.blocking) {
    return (
      <button
        className={GRAY}
        disabled={busy}
        onClick={() => {
          if (confirm(`Bỏ chặn ${name}?`)) a.unblock.mutate(userId, onError);
        }}
      >
        <Ban className="h-4 w-4" />
        Bỏ chặn
      </button>
    );
  }

  if (r.blockedBy) {
    return (
      <span className="text-sm text-gray-500">
        Bạn không thể tương tác với người này.
      </span>
    );
  }

  const followItem: Item = r.following
    ? {
        label: "Bỏ theo dõi",
        icon: UserX,
        onClick: () => a.unfollow.mutate(userId, onError),
      }
    : {
        label: r.followedBy ? "Theo dõi lại" : "Theo dõi",
        icon: Rss,
        onClick: () => a.follow.mutate(userId, onError),
      };

  const blockItem: Item = {
    label: "Chặn",
    icon: Ban,
    danger: true,
    onClick: () => {
      if (
        confirm(
          `Chặn ${name}? Hai bạn sẽ hủy kết bạn, bỏ theo dõi nhau và không thấy bài viết của nhau.`,
        )
      ) {
        a.block.mutate(userId, onError);
      }
    },
  };

  const reportItem: Item = {
    label: "Báo cáo trang cá nhân",
    icon: Flag,
    onClick: () => setReporting(true),
  };

  let primary: ReactNode;
  if (r.friend) {
    primary = (
      <Dropdown
        className={GRAY}
        disabled={busy}
        trigger={
          <>
            <UserCheck className="h-4 w-4" />
            Bạn bè
            <ChevronDown className="h-4 w-4" />
          </>
        }
        items={[
          followItem,
          {
            label: "Hủy kết bạn",
            icon: UserX,
            danger: true,
            onClick: () => {
              if (confirm(`Hủy kết bạn với ${name}?`))
                a.unfriend.mutate(userId, onError);
            },
          },
        ]}
      />
    );
  } else if (r.requestReceived) {
    primary = (
      <Dropdown
        className={PRIMARY}
        disabled={busy}
        trigger={
          <>
            <UserPlus className="h-4 w-4" />
            Phản hồi
            <ChevronDown className="h-4 w-4" />
          </>
        }
        items={[
          {
            label: "Xác nhận",
            icon: UserCheck,
            onClick: () => a.accept.mutate(userId, onError),
          },
          {
            label: "Xóa lời mời",
            icon: UserX,
            danger: true,
            onClick: () => a.reject.mutate(userId, onError),
          },
        ]}
      />
    );
  } else if (r.requestSent) {
    primary = (
      <button
        className={GRAY}
        disabled={busy}
        onClick={() => a.cancel.mutate(userId, onError)}
      >
        <UserX className="h-4 w-4" />
        Hủy lời mời
      </button>
    );
  } else {
    primary = (
      <button
        className={PRIMARY}
        disabled={busy}
        onClick={() => a.send.mutate(userId, onError)}
      >
        <UserPlus className="h-4 w-4" />
        Thêm bạn bè
      </button>
    );
  }

  return (
    <div className="flex flex-col items-center gap-1 md:items-end">
      <div className="flex gap-2">
        {primary}

        {/* Bạn bè thì theo dõi nằm trong menu "Bạn bè ▾" */}
        {!r.friend && (
          <button className={GRAY} disabled={busy} onClick={followItem.onClick}>
            <Rss className="h-4 w-4" />
            {r.following ? "Đang theo dõi" : followItem.label}
          </button>
        )}

        <button
          className={GRAY}
          onClick={startChat}
          disabled={openConversation.isPending}
        >
          <MessageCircle className="h-4 w-4" />
          Nhắn tin
        </button>

        <Dropdown
          className={`${GRAY} px-3`}
          trigger={<MoreHorizontal className="h-4 w-4" />}
          items={[reportItem, blockItem]}
        />

        {reporting && (
          <ReportDialog
            targetType="USER"
            targetId={userId}
            targetName={name}
            onClose={() => setReporting(false)}
          />
        )}
      </div>

      {r.mutualFriendCount > 0 && (
        <span className="text-xs text-gray-500">
          {r.mutualFriendCount} bạn chung
        </span>
      )}
    </div>
  );
}
