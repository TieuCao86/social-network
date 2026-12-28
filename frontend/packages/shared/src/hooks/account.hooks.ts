import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";

import type { ApiClient } from "../api/api-client";
import { queryKeys } from "../constants/queryKeys";
import { createAccountService } from "../services/account.service";
import type { UserSettings, UserSettingsUpdate } from "../types/account";

export const accountKeys = {
  settings: () => ["account", "settings"] as const,
  username: (u: string) => ["account", "username", u.toLowerCase()] as const,
};

export const createAccountHooks = (client: ApiClient) => {
  const service = createAccountService(client);

  const useSettings = () => useQuery({ queryKey: accountKeys.settings(), queryFn: service.getSettings });

  /** Lưu ngay khi bật/tắt; đổi giao diện trước, lỗi thì trả lại */
  const useUpdateSettings = () => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: (body: UserSettingsUpdate) => service.updateSettings(body),
      onMutate: async (body) => {
        await qc.cancelQueries({ queryKey: accountKeys.settings() });
        const prev = qc.getQueryData<UserSettings>(accountKeys.settings());
        if (prev) qc.setQueryData<UserSettings>(accountKeys.settings(), { ...prev, ...body });
        return { prev };
      },
      onError: (_e, _b, ctx) => {
        if (ctx?.prev) qc.setQueryData(accountKeys.settings(), ctx.prev);
      },
      onSuccess: (data) => qc.setQueryData(accountKeys.settings(), data),
    });
  };

  const useSendVerification = () => useMutation({ mutationFn: service.sendVerification });

  const useVerifyEmail = () => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: (code: string) => service.verifyEmail(code),
      onSuccess: () => qc.invalidateQueries({ queryKey: queryKeys.auth.me() }),
    });
  };

  /** @username → userId (để mở trang cá nhân) */
  const useUserIdByUsername = (username?: string) =>
    useQuery({
      queryKey: accountKeys.username(username ?? ""),
      queryFn: () => service.userIdByUsername(username!),
      enabled: !!username,
      staleTime: 5 * 60_000,
      retry: false,
    });

  return { useSettings, useUpdateSettings, useSendVerification, useVerifyEmail, useUserIdByUsername };
};
