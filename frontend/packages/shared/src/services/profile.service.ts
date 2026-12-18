// services/profile.service.ts – MỚI
import type { ApiClient } from "../api/api-client";
import { unwrap, unwrapVoid } from "../api/unwrap";
import type { ChangePasswordRequest, ProfileResponse, UpdateProfileRequest, UserResponse } from "../types";

export const createProfileService = (client: ApiClient) => ({
  getMyProfile: () => unwrap(client.get<ProfileResponse>("/api/profiles/me")),

  getProfile: (userId: string) =>
    unwrap(client.get<ProfileResponse>(`/api/profiles/${userId}`), "Không tìm thấy người dùng"),

  updateProfile: (body: UpdateProfileRequest) =>
    unwrap(client.put<UserResponse>("/api/users/profile", body), "Cập nhật thất bại"),

  changePassword: (body: ChangePasswordRequest) =>
    unwrapVoid(client.put<null>("/api/users/me/password", body), "Đổi mật khẩu thất bại"),
});