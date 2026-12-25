import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";

import type { ApiClient } from "../api/api-client";
import { createFileService } from "../services/file.service";
import { createStoryService } from "../services/story.service";
import type { StoryGroupResponse, StoryMediaType } from "../types/story";
import type { UploadInput } from "../types";

export const storyKeys = {
  all: ["stories"] as const,
  feed: () => [...storyKeys.all, "feed"] as const,
  viewers: (storyId: string) => [...storyKeys.all, "viewers", storyId] as const,
};

export interface StoryDraft {
  /** Ảnh/video; bỏ trống nếu là tin chữ */
  file?: UploadInput;
  mediaType?: StoryMediaType;
  caption?: string;
  background?: string;
}

export const createStoryHooks = (client: ApiClient) => {
  const service = createStoryService(client);
  const fileService = createFileService(client);

  const useStoryFeed = (enabled = true) =>
    useQuery({
      queryKey: storyKeys.feed(),
      queryFn: service.feed,
      enabled,
      staleTime: 60_000,
      refetchInterval: 5 * 60_000, // tin hết hạn tự rơi khỏi danh sách
    });

  const useCreateStory = () => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: async (d: StoryDraft) => {
        let fileId: string | undefined;
        if (d.file) fileId = (await fileService.upload(d.file)).fileId;
        return service.create({
          fileId,
          mediaType: fileId ? d.mediaType : undefined,
          caption: d.caption?.trim() || undefined,
          background: fileId ? undefined : d.background,
        });
      },
      onSuccess: () => qc.invalidateQueries({ queryKey: storyKeys.feed() }),
    });
  };

  /** Đánh dấu đã xem, cập nhật vòng màu ngay (không chờ tải lại) */
  const useMarkStoryViewed = () => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: service.markViewed,
      onMutate: (storyId: string) => {
        qc.setQueryData<StoryGroupResponse[]>(storyKeys.feed(), (old) =>
          old?.map((g) => {
            if (!g.stories.some((s) => s.storyId === storyId)) return g;
            const stories = g.stories.map((s) => (s.storyId === storyId ? { ...s, viewedByMe: true } : s));
            return { ...g, stories, hasUnseen: g.hasUnseen && stories.some((s) => !s.viewedByMe) };
          }),
        );
      },
    });
  };

  const useStoryViewers = (storyId?: string | null) =>
    useQuery({
      queryKey: storyKeys.viewers(storyId ?? ""),
      queryFn: () => service.viewers(storyId!),
      enabled: !!storyId,
    });

  const useDeleteStory = () => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: service.remove,
      onSuccess: () => qc.invalidateQueries({ queryKey: storyKeys.feed() }),
    });
  };

  return { useStoryFeed, useCreateStory, useMarkStoryViewed, useStoryViewers, useDeleteStory };
};
