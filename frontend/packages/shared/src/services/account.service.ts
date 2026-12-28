import type { ApiClient } from "../api/api-client";
import { unwrap, unwrapVoid } from "../api/unwrap";
import type { UserSettings, UserSettingsUpdate } from "../types/account";

/** Cài đặt, xác minh email, tra username */
export const createAccountService = (client: ApiClient) => ({
  getSettings: () => unwrap(client.get<UserSettings>("/api/users/me/settings"), "Không tải được cài đặt"),

  updateSettings: (body: UserSettingsUpdate) =>
    unwrap(client.patch<UserSettings>("/api/users/me/settings", body), "Không lưu được cài đặt"),

  sendVerification: () =>
    unwrapVoid(client.post<null>("/api/auth/email-verification/send"), "Không gửi được mã xác minh"),

  verifyEmail: (code: string) =>
    unwrapVoid(client.post<null>("/api/auth/email-verification/verify", { code }), "Mã xác minh không đúng"),

  userIdByUsername: (username: string) =>
    unwrap(client.get<{ userId: string }>(`/api/users/by-username/${encodeURIComponent(username)}`), "Không tìm thấy người dùng"),
});
