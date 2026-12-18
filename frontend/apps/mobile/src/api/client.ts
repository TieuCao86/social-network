import {
  attachRefreshInterceptor,
  createApiClient,
  createAxiosApiClient,
  setApiClient,
  createProfileHooks,
  createRelationshipHooks,
  createPostHooks,
  type ApiResponse,
  type LoginResponse,
} from "@social/shared";

import { ACCESS_TOKEN_KEY, session } from "../auth/session";
import { tokenStorage } from "./tokenStorage";

export const API_URL = process.env.EXPO_PUBLIC_API_URL || "http://localhost:8080";

const axiosClient = createApiClient(API_URL);

// Instance riêng cho refresh: tạo bằng createApiClient, KHÔNG gắn interceptor
const refreshClient = createApiClient(API_URL, {
  timeout: 15000,
  headers: { "X-Client-Type": "MOBILE" },
});

axiosClient.interceptors.request.use(async (config) => {
  config.headers.set("X-Client-Type", "MOBILE");

  const token = await tokenStorage.getItem(ACCESS_TOKEN_KEY);
  if (token) config.headers.set("Authorization", `Bearer ${token}`);

  return config;
});

// (1) refresh – gắn TRƯỚC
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

// (2) bóc lỗi – gắn SAU
axiosClient.interceptors.response.use(
  (r) => r,
  (error) => Promise.reject(error.response?.data || error),
);

export const apiClient = createAxiosApiClient(axiosClient);
setApiClient(apiClient);

export const profile = createProfileHooks(apiClient);
export const relationship = createRelationshipHooks(apiClient);
export const post = createPostHooks(apiClient);