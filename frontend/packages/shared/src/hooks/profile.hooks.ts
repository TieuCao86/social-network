// hooks/profile.hooks.ts – MỚI
import {
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import { useRef, useState } from "react";

import type { ApiClient } from "../api/api-client";
import { queryKeys } from "../constants/queryKeys";
import { createFileService } from "../services/file.service";
import { createProfileService } from "../services/profile.service";
import { createUserService } from "../services/user.service";
import type {
  ChangePasswordRequest,
  ProfileResponse,
  UpdateProfileRequest,
  UploadInput,
} from "../types";

export const createProfileHooks = (client: ApiClient) => {
  const profileService = createProfileService(client);
  const fileService = createFileService(client);
  const userService = createUserService(client);

  const useMyProfile = () =>
    useQuery({
      queryKey: queryKeys.profiles.me(),
      queryFn: profileService.getMyProfile,
    });

  const useProfile = (userId?: string) =>
    useQuery({
      queryKey: queryKeys.profiles.detail(userId ?? ""),
      queryFn: () => profileService.getProfile(userId!),
      enabled: !!userId,
      retry: false, // 404 = bị chặn/không tồn tại
    });

  /**
   * Backend PUT ghi đè toàn bộ: field text thiếu → thành null.
   * Hook tự gộp với hồ sơ hiện tại, nên component chỉ cần truyền phần thay đổi.
   */
  const useUpdateProfile = () => {
    const qc = useQueryClient();

    return useMutation({
      mutationFn: async (changes: UpdateProfileRequest) => {
        const current = await qc.ensureQueryData<ProfileResponse>({
          queryKey: queryKeys.profiles.me(),
          queryFn: () => profileService.getMyProfile(),
        });

        return profileService.updateProfile({
          fullName: current.fullName ?? null,
          bio: current.bio ?? null,
          website: current.website ?? null,
          location: current.location ?? null,
          birthDate: current.birthDate ?? null,
          ...changes,
        });
      },

      onMutate: async (changes) => {
        await qc.cancelQueries({ queryKey: queryKeys.profiles.me() });
        const previous = qc.getQueryData<ProfileResponse>(
          queryKeys.profiles.me(),
        );
        if (previous) {
          const { avatarFileId, coverFileId, ...text } = changes;
          qc.setQueryData<ProfileResponse>(queryKeys.profiles.me(), {
            ...previous,
            ...(text as Partial<ProfileResponse>),
          });
        }
        return { previous };
      },

      onError: (_e, _v, ctx) => {
        if (ctx?.previous)
          qc.setQueryData(queryKeys.profiles.me(), ctx.previous);
      },

      onSettled: () => {
        qc.invalidateQueries({ queryKey: queryKeys.profiles.all });
        qc.invalidateQueries({ queryKey: queryKeys.auth.me() }); // navbar đang dùng useMe
      },
    });
  };

  const useUploadFile = () => {
    const [progress, setProgress] = useState(0);
    const abortRef = useRef<AbortController | null>(null);

    const mutation = useMutation({
      mutationFn: (file: UploadInput) => {
        abortRef.current = new AbortController();
        setProgress(0);
        return fileService.upload(file, {
          onProgress: setProgress,
          signal: abortRef.current.signal,
        });
      },
      onSettled: () => {
        abortRef.current = null;
      },
    });

    return { ...mutation, progress, cancel: () => abortRef.current?.abort() };
  };

  /** Upload ảnh rồi gắn vào hồ sơ, gói 2 bước làm 1 */
  const useChangeProfileImage = (kind: "avatar" | "cover") => {
    const upload = useUploadFile();
    const update = useUpdateProfile();

    const change = async (file: UploadInput) => {
      const uploaded = await upload.mutateAsync(file);
      await update.mutateAsync(
        kind === "avatar"
          ? { avatarFileId: uploaded.fileId }
          : { coverFileId: uploaded.fileId },
      );
    };

    return {
      change,
      progress: upload.progress,
      cancel: upload.cancel,
      isPending: upload.isPending || update.isPending,
      error: upload.error ?? update.error,
    };
  };

  const useChangePassword = () =>
    useMutation({
      mutationFn: (body: ChangePasswordRequest) =>
        profileService.changePassword(body),
    });

  const useSearchUsers = (keyword: string, size = 15) =>
    useInfiniteQuery({
      queryKey: queryKeys.search.users(keyword),
      queryFn: ({ pageParam }) =>
        userService.searchUsers(keyword, pageParam, size),
      initialPageParam: 0,
      getNextPageParam: (last) => (last.last ? undefined : last.number + 1),
      enabled: keyword.trim().length > 0,
    });

  return {
    useMyProfile,
    useProfile,
    useUpdateProfile,
    useUploadFile,
    useChangeProfileImage,
    useChangePassword,
    useSearchUsers,
  };
};
