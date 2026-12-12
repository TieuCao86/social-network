import {
  createApiClient,
  createAxiosApiClient,
  setApiClient,
} from "@social/shared";

import { ACCESS_TOKEN_KEY, session } from "../auth/session";
import { tokenStorage } from "./tokenStorage";

// 1. Tạo Axios instance
const axiosClient = createApiClient(
  process.env.EXPO_PUBLIC_API_URL || "http://localhost:8080",
);

// 2. Request interceptor
axiosClient.interceptors.request.use(
  async (config) => {
    config.headers.set("X-Client-Type", "MOBILE");

    const token = await tokenStorage.getItem(ACCESS_TOKEN_KEY);

    if (token) {
      config.headers.set("Authorization", `Bearer ${token}`);
    }

    return config;
  },
  (error) => Promise.reject(error),
);

// 3. Response interceptor
axiosClient.interceptors.response.use(
  (response) => response,

  async (error) => {
    const url: string = error.config?.url ?? "";
    const isAuthEndpoint =
      url.includes("/auth/login") || url.includes("/auth/register");

    // Token hết hạn / không hợp lệ: xoá token, xoá cache, về màn Login
    if (
      error.response?.status === 401 &&
      !isAuthEndpoint &&
      session.getStatus() === "signedIn"
    ) {
      await session.signOut();
    }

    return Promise.reject(error.response?.data || error);
  },
);

// 4. AxiosInstance → ApiClient
export const apiClient = createAxiosApiClient(axiosClient);

// 5. Đăng ký cho Shared
setApiClient(apiClient);
