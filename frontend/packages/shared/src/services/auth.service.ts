import type { ApiClient } from "../api/api-client";
import { unwrap, unwrapVoid } from "../api/unwrap";
import type { LoginRequest, LoginResponse, RegisterRequest, UserResponse } from "../types";

export const createAuthService = (client: ApiClient) => ({
  login: async (body: LoginRequest): Promise<LoginResponse> => {
    const res = await client.post<LoginResponse>("/api/auth/login", body);

    if (!res.success || !res.data) {
      throw new Error(res.message || "Đăng nhập thất bại");
    }

    return res.data;
  },

  register: (body: RegisterRequest) =>
    unwrap(client.post<UserResponse>("/api/auth/register", body), "Đăng ký thất bại"),

  logout: (refreshToken?: string) =>
    unwrapVoid(
      client.post<null>("/api/auth/logout", refreshToken ? { refreshToken } : undefined),
      "Đăng xuất thất bại",
    ),

  /** Luôn báo thành công (không lộ email có tồn tại hay không) */
  forgotPassword: (email: string) =>
    unwrapVoid(client.post<null>("/api/auth/forgot-password", { email }), "Không gửi được mã"),

  resetPassword: (body: { email: string; otp: string; newPassword: string; confirmPassword: string }) =>
    unwrapVoid(client.post<null>("/api/auth/reset-password", body), "Không đặt lại được mật khẩu"),
});