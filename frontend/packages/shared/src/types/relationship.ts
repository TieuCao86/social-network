import type { RelationshipStatus } from "./user";

export type FriendshipStatus =
  | "PENDING"
  | "ACCEPTED"
  | "BLOCKED";

export interface UserCard {
  userId: string;
  username: string;
  fullName: string | null;
  avatarUrl: string | null;
  mutualFriendCount: number;
  since: string | null;
}

// Thay RelationshipResponse cũ
export interface RelationshipResponse {
  userId: string;
  relationshipStatus: RelationshipStatus;
  friend: boolean;
  requestSent: boolean;
  requestReceived: boolean;
  following: boolean;
  followedBy: boolean;
  blocking: boolean;
  blockedBy: boolean;
  mutualFriendCount: number;
}

export interface FriendshipResponse {
  friendshipId: string;
  requesterId: string;
  addresseeId: string;
  status: FriendshipStatus;
  createdAt: string;
  updatedAt: string;
}

export interface FollowResponse {
  followId: string;
  followerId: string;
  followingId: string;
  createdAt: string;
  updatedAt: string;
}

export type RelationList = "friends" | "received" | "sent" | "followers" | "following" | "blocked";