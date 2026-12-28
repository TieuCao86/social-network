export type PostVisibility =
  | "PUBLIC"
  | "FRIENDS"
  | "PRIVATE";

export type PostStatus =
  | "ACTIVE"
  | "ARCHIVED"
  | "DELETED";

export type MediaType =
  | "IMAGE"
  | "VIDEO"
  | "AUDIO"
  | "DOCUMENT";

export const ReactionType = {
  LIKE: "LIKE",
  LOVE: "LOVE",
  HAHA: "HAHA",
  WOW: "WOW",
  SAD: "SAD",
  ANGRY: "ANGRY",
} as const;

export type ReactionType =
  (typeof ReactionType)[keyof typeof ReactionType];

export interface PostAuthorResponse {
  userId: string;
  username: string;
  fullName: string | null;
  avatarFileId: string | null;
  avatarUrl: string | null;
}

export interface MediaItemResponse {
  mediaId: string;
  fileId: string;
  type: MediaType;
  sortOrder: number;
  reactionCount: number;
  url: string;  
}

export interface PostUpdateRequest {
  content?: string;
  visibility: PostVisibility;
  mediaList?: PostMediaRequest[];
}

export interface PostResponse {
  postId: string;
  author: PostAuthorResponse;
  content: string;
  visibility: PostVisibility;
  totalReactions: number;
  commentCount: number;
  shareCount: number;
  currentUserReaction: ReactionType | null;
  topReactions: ReactionType[];
  mediaList: MediaItemResponse[];
  savedByMe?: boolean;
  /** Bài gốc nếu đây là bài chia sẻ (null khi bài gốc không còn xem được) */
  sharedPost?: PostResponse | null;
  /** Đây là bài chia sẻ nhưng bài gốc đã bị xoá hoặc ẩn */
  sharedPostUnavailable?: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface ReactionResponse {
  reacted: boolean;
  currentUserReaction: ReactionType | null;
  totalReactions: number;
  reactionCounts: Partial<Record<ReactionType, number>>;
}

export interface ReactionUserResponse {
  reactionId: string;
  userId: string;
  username: string;
  email: string;
  reactionType: ReactionType;
  createdAt: string;
}

export interface PostMediaRequest {
  fileId: string;
  type: MediaType;
}

export interface PostCreateRequest {
  content?: string;
  visibility?: PostVisibility;
  mediaList?: PostMediaRequest[];
  /** Chia sẻ bài viết này */
  sharedPostId?: string;
}

export interface ReactionRequest {
  type: ReactionType;
}