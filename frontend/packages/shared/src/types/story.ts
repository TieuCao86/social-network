export type StoryMediaType = "IMAGE" | "VIDEO";

export interface StoryAuthor {
  userId: string;
  username: string | null;
  fullName: string | null;
  avatarUrl: string | null;
}

export interface StoryResponse {
  storyId: string;
  authorId: string;
  mediaUrl: string | null;
  mediaType: StoryMediaType | null;
  caption: string | null;
  /** Mã nền của tin chữ, xem STORY_BACKGROUNDS */
  background: string | null;
  createdAt: string;
  expiresAt: string;
  viewedByMe: boolean;
  /** Chỉ có với tin của chính mình */
  viewCount: number | null;
}

export interface StoryGroupResponse {
  author: StoryAuthor;
  stories: StoryResponse[];
  hasUnseen: boolean;
}

export interface StoryViewerResponse {
  user: StoryAuthor;
  viewedAt: string;
}

export interface StoryCreateRequest {
  fileId?: string;
  mediaType?: StoryMediaType;
  caption?: string;
  background?: string;
}

/** Nền cho tin chữ: mã lưu ở backend → gradient CSS */
export const STORY_BACKGROUNDS: Record<string, string> = {
  teal: "linear-gradient(135deg, #0d9488, #0e7490)",
  sunset: "linear-gradient(135deg, #f97316, #db2777)",
  ocean: "linear-gradient(135deg, #2563eb, #7c3aed)",
  forest: "linear-gradient(135deg, #15803d, #65a30d)",
  night: "linear-gradient(135deg, #111827, #4b5563)",
  rose: "linear-gradient(135deg, #e11d48, #9333ea)",
};

export const storyBackground = (key?: string | null) =>
  STORY_BACKGROUNDS[key ?? ""] ?? STORY_BACKGROUNDS.teal;
