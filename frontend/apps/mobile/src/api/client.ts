import {
  attachRefreshInterceptor,
  createApiClient,
  createAxiosApiClient,
  setApiClient,
  createCommentHooks,
  createPostHooks,
  createProfileHooks,
  createRelationshipHooks,
  createNotificationHooks,
  type ApiResponse,
  type LoginResponse,
} from "@social/shared";

import { ACCESS_TOKEN_KEY, session } from "../auth/session";
import { tokenStorage } from "./tokenStorage";

export const API_URL = process.env.EXPO_PUBLIC_API_URL || "http://localhost:8080";

// 1. Axios instance chính
const axiosClient = createApiClient(API_URL);

// Instance riêng cho refresh: KHÔNG gắn interceptor
const refreshClient = createApiClient(API_URL, {
  timeout: 15000,
  headers: { "X-Client-Type": "MOBILE" },
});

// 2. Gắn header cho mọi request
axiosClient.interceptors.request.use(async (config) => {
  config.headers.set("X-Client-Type", "MOBILE");

  const token = await tokenStorage.getItem(ACCESS_TOKEN_KEY);
  if (token) config.headers.set("Authorization", `Bearer ${token}`);

  return config;
});

// 3. Tự refresh khi 401 (gắn TRƯỚC)
attachRefreshInterceptor(axiosClient, {
  refresh: async () => {
    const refreshToken = await session.getRefreshToken();
    if (!refreshToken) throw new Error("NO_REFRESH_TOKEN");

    const { data } = await refreshClient.post<ApiResponse<LoginResponse>>(
      "/api/auth/refresh",
      { refreshToken },
    );

    const tokens = data.data;
    if (!tokens?.accessToken || !tokens.refreshToken) {
      throw new Error("REFRESH_RESPONSE_INVALID");
    }

    await session.saveTokens(tokens.accessToken, tokens.refreshToken);
  },
  onSessionExpired: () => session.signOut(),
});

// 4. Bóc body lỗi cho UI (gắn SAU)
axiosClient.interceptors.response.use(
  (r) => r,
  (error) => Promise.reject(error.response?.data || error),
);

// 5. ApiClient cho shared
export const apiClient = createAxiosApiClient(axiosClient);
setApiClient(apiClient);

// 6. Hooks: luôn tạo SAU apiClient
export const profile = createProfileHooks(apiClient);
export const relationship = createRelationshipHooks(apiClient);
export const post = createPostHooks(apiClient);
export const comment = createCommentHooks(apiClient);
export const notification = createNotificationHooks(apiClient);