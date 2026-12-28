import type { NotificationResponse, NotificationType } from "../types/notification";

const PROFILE_TYPES: NotificationType[] = ["FRIEND_REQUEST", "FRIEND_ACCEPTED", "NEW_FOLLOWER"];
const GROUP_TYPES: NotificationType[] = ["POST_REACTION", "POST_COMMENT"];

const VERB: Record<NotificationType, string> = {
  FRIEND_REQUEST: "đã gửi cho bạn lời mời kết bạn.",
  FRIEND_ACCEPTED: "đã chấp nhận lời mời kết bạn của bạn.",
  NEW_FOLLOWER: "đã bắt đầu theo dõi bạn.",
  POST_REACTION: "đã bày tỏ cảm xúc về bài viết của bạn.",
  POST_COMMENT: "đã bình luận về bài viết của bạn.",
  COMMENT_REPLY: "đã trả lời bình luận của bạn.",
  FRIEND_POST: "vừa đăng một bài viết mới.",
  NEW_MESSAGE: "đã gửi cho bạn một tin nhắn.",
  MENTION: "đã nhắc đến bạn.",
  POST_SHARED: "đã chia sẻ bài viết của bạn.",
};

/** Bấm vào thông báo thì đi đâu */
export function notificationTarget(n: NotificationResponse): { kind: "profile" | "post"; id: string } {
  return { kind: PROFILE_TYPES.includes(n.type) ? "profile" : "post", id: n.referenceId };
}

/** Tách tên (in đậm) và phần còn lại; tên hiển thị theo dữ liệu mới nhất */
export function notificationParts(n: NotificationResponse): { actor: string; rest: string } {
  const name = n.actor.fullName || n.actor.username || "Ai đó";
  const others = n.actorCount > 1 ? ` và ${n.actorCount - 1} người khác` : "";
  return { actor: name + others, rest: VERB[n.type] ?? n.content };
}

/** Cùng nhóm gom (để bỏ dòng cũ khỏi cache khi có dòng gom mới) */
export function isSameGroup(a: NotificationResponse, b: NotificationResponse): boolean {
  return GROUP_TYPES.includes(a.type) && a.type === b.type && a.referenceId === b.referenceId;
}