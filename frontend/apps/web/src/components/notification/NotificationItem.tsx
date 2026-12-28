import { useNavigate } from "react-router-dom";
import {
  AtSign,
  Share2,
  FileText,
  Heart,
  Mail,
  MessageCircle,
  Rss,
  UserCheck,
  UserPlus,
  type LucideIcon,
} from "lucide-react";
import {
  formatRelativeTime,
  notificationParts,
  notificationTarget,
  type NotificationResponse,
  type NotificationType,
} from "@social/shared";

import { notification } from "../../api/client";
import { Avatar } from "../ui/Avatar";

const BADGE: Record<NotificationType, { icon: LucideIcon; bg: string }> = {
  FRIEND_REQUEST: { icon: UserPlus, bg: "bg-teal-600" },
  FRIEND_ACCEPTED: { icon: UserCheck, bg: "bg-teal-600" },
  NEW_FOLLOWER: { icon: Rss, bg: "bg-sky-500" },
  POST_REACTION: { icon: Heart, bg: "bg-rose-500" },
  POST_COMMENT: { icon: MessageCircle, bg: "bg-emerald-500" },
  COMMENT_REPLY: { icon: MessageCircle, bg: "bg-emerald-500" },
  FRIEND_POST: { icon: FileText, bg: "bg-indigo-500" },
  NEW_MESSAGE: { icon: Mail, bg: "bg-violet-500" },
  MENTION: { icon: AtSign, bg: "bg-teal-600" },
  POST_SHARED: { icon: Share2, bg: "bg-orange-500" },
};

type Props = {
  n: NotificationResponse;
  compact?: boolean;
  /** Gọi sau khi bấm (vd. đóng dropdown) */
  onOpen?: () => void;
};

export function NotificationItem({ n, compact, onOpen }: Props) {
  const navigate = useNavigate();
  const markRead = notification.useMarkRead();
  const { actor, rest } = notificationParts(n);
  const { icon: Icon, bg } = BADGE[n.type];

  const open = () => {
    if (!n.read) markRead.mutate(n.id);
    const target = notificationTarget(n);
    navigate(target.kind === "profile" ? `/profile/${target.id}` : `/posts/${target.id}`);
    onOpen?.();
  };

  return (
    <button
      type="button"
      onClick={open}
      className="flex w-full items-center gap-3 rounded-lg p-2 text-left transition hover:bg-gray-100"
    >
      <div className="relative shrink-0">
        <Avatar path={n.actor.avatarUrl} name={n.actor.fullName || n.actor.username} size={compact ? 52 : 60} />
        <span
          className={`absolute -bottom-1 -right-1 flex h-6 w-6 items-center justify-center rounded-full ring-2 ring-white ${bg}`}
        >
          <Icon className="h-3.5 w-3.5 text-white" />
        </span>
      </div>

      <div className="min-w-0 flex-1">
        <p className={`text-[15px] leading-snug ${n.read ? "text-gray-600" : "text-gray-900"}`}>
          <strong className="font-semibold">{actor}</strong> {rest}
        </p>
        <p className={`mt-0.5 text-xs ${n.read ? "text-gray-500" : "font-semibold text-teal-600"}`}>
          {formatRelativeTime(n.createdAt)}
        </p>
      </div>

      {!n.read && <span className="h-3 w-3 shrink-0 rounded-full bg-teal-600" aria-label="Chưa đọc" />}
    </button>
  );
}