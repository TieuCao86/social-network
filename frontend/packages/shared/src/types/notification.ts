export type NotificationType =
  | "FRIEND_REQUEST"
  | "FRIEND_ACCEPTED"
  | "NEW_FOLLOWER"
  | "POST_REACTION"
  | "POST_COMMENT"
  | "COMMENT_REPLY"
  | "FRIEND_POST"
  | "NEW_MESSAGE"
  | "MENTION"
  | "POST_SHARED";

export interface NotificationActor {
  userId: string;
  username: string | null;
  fullName: string | null;
  avatarUrl: string | null;
}

export interface NotificationResponse {
  id: string;
  type: NotificationType;
  actor: NotificationActor;
  /** Số người trong nhóm (>= 1) */
  actorCount: number;
  /** Bài viết hoặc người dùng, tuỳ type */
  referenceId: string;
  content: string;
  read: boolean;
  createdAt: string;
}

/** Gói nhận qua /user/queue/notifications; notification = null khi chỉ số chưa đọc đổi */
export interface NotificationSocketMessage {
  notification: NotificationResponse | null;
  unreadCount: number;
}

export type PushPlatform = "ios" | "android";