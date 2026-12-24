import { useInfiniteQuery, useMutation, useQueryClient } from "@tanstack/react-query";

import type { ApiClient } from "../api/api-client";
import { unwrap, unwrapVoid } from "../api/unwrap";
import { queryKeys } from "../constants/queryKeys";
import { patchPost, restore, snapshot } from "../query/postCache";
import { createLibraryService } from "../services/library.service";

/** Đặt dưới tiền tố posts.all để patchPost (react, sửa, xoá bài) cũng cập nhật 2 danh sách này */
export const libraryKeys = {
  saved: () => [...queryKeys.posts.all, "saved"] as const,
  search: (q: string) => [...queryKeys.posts.all, "search", q] as const,
};

export const createLibraryHooks = (client: ApiClient) => {
  const service = createLibraryService(client);

  const useSavedPosts = (size = 10) =>
    useInfiniteQuery({
      queryKey: libraryKeys.saved(),
      queryFn: ({ pageParam }) => unwrap(service.getSaved(pageParam, size)),
      initialPageParam: null as string | null,
      getNextPageParam: (last) => (last.hasNext ? last.nextCursor : undefined),
    });

  const useSearchPosts = (q: string, size = 10) => {
    const query = q.trim();
    return useInfiniteQuery({
      queryKey: libraryKeys.search(query),
      queryFn: ({ pageParam }) => unwrap(service.search(query, pageParam, size)),
      initialPageParam: null as string | null,
      getNextPageParam: (last) => (last.hasNext ? last.nextCursor : undefined),
      enabled: query.length > 0,
      staleTime: 30_000,
    });
  };

  /** Lưu / bỏ lưu, cập nhật cờ savedByMe ngay trên mọi danh sách đang cache */
  const useToggleSave = () => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: ({ postId, saved }: { postId: string; saved: boolean }) =>
        saved
          ? unwrapVoid(service.unsave(postId), "Không thể bỏ lưu bài viết")
          : unwrapVoid(service.save(postId), "Không thể lưu bài viết"),
      onMutate: async ({ postId, saved }) => {
        await qc.cancelQueries({ queryKey: queryKeys.posts.all });
        const snap = snapshot(qc, queryKeys.posts.all);
        patchPost(qc, postId, (p) => ({ ...p, savedByMe: !saved }));
        return { snap };
      },
      onError: (_e, _v, ctx) => restore(qc, ctx?.snap),
      onSettled: () => qc.invalidateQueries({ queryKey: libraryKeys.saved() }),
    });
  };

  return { useSavedPosts, useSearchPosts, useToggleSave };
};
