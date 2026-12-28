export type MessagePrivacy = "EVERYONE" | "FRIENDS" | "NOBODY";

export interface UserSettings {
  privateAccount: boolean;
  allowTagging: boolean;
  language: string;
  theme: string;
  messagePrivacy: MessagePrivacy;
  searchable: boolean;
  notifyReactions: boolean;
  notifyComments: boolean;
  notifyFriendRequests: boolean;
  notifyFollowers: boolean;
  notifyMentions: boolean;
  notifyShares: boolean;
}

export type UserSettingsUpdate = Partial<UserSettings>;
