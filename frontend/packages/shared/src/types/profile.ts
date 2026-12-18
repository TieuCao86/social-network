// types/profile.ts – MỚI
import type { RelationshipStatus } from "./user";

export interface ProfileResponse {
  userId: string;
  username: string;
  fullName?: string;
  avatarUrl?: string;          // dạng "/api/files/{id}"
  coverUrl?: string;
  bio?: string;
  website?: string;
  location?: string;
  birthDate?: string;          // "yyyy-MM-dd", chỉ có khi self
  friendCount: number;
  followerCount: number;
  followingCount: number;
  postCount: number;
  self: boolean;
  relationshipStatus?: RelationshipStatus;
}

export interface UpdateProfileRequest {
  fullName?: string | null;
  bio?: string | null;
  website?: string | null;
  location?: string | null;
  birthDate?: string | null;
  avatarFileId?: string;
  coverFileId?: string;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
  confirmPassword: string;
}

export interface FileResponse {
  fileId: string;
  originalName: string;
  contentType: string;
  sizeBytes: number;
  url: string;
  createdAt: string;
}

/** Web: Blob/File. Mobile: object từ expo-image-picker */
export type UploadInput = Blob | { uri: string; name: string; type: string };