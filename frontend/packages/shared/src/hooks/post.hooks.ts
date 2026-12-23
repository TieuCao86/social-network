import {
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import { useRef, useState } from "react";

import type { ApiClient } from "../api/api-client";
import { unwrap } from "../api/unwrap";
import { queryKeys } from "../constants/queryKeys";
import {
  applyReaction,
  patchPost,
  removePost,
  restore,
  snapshot,
  topFromCounts,
} from "../query/postCache";
import { createFileService } from "../services/file.service";
import { createPostService } from "../services/post.service";
import type {
  PostCreateRequest,
  PostMediaRequest,
  PostUpdateRequest,
  ReactionRequest,
  UploadInput,
} from "../types";

/** Một ảnh/video trong form đăng/sửa bài: file mới (file) hoặc media có sẵn (fileId). */
export type MediaDraft = {
  key: string;
  kind: "IMAGE" | "VIDEO";
  file?: UploadInput;
  fileId?: string;
};

export const createPostHooks = (client: ApiClient) => {
  const postService = createPostService(client);
  const fileService = createFileService(client);

  // ============================================================
  // QUERIES
  // ============================================================

  /** Bảng tin, phân trang cursor */
  const useFeed = (size = 10) =>
    useInfiniteQuery({
      queryKey: queryKeys.posts.feed(),
      queryFn: ({ pageParam }) => unwrap(postService.getFeed(pageParam, size)),
      initialPageParam: null as string | null,
      getNextPageParam: (last) => (last.hasNext ? last.nextCursor : undefined),
    });

  /**
   * Bài gợi ý (đang được quan tâm) để nối sau bảng tin.
   * enabled=false: chưa gọi API (VD bảng tin còn bài thì chưa cần).
   */
  const useDiscover = (enabled: boolean, size = 10) =>
    useInfiniteQuery({
      queryKey: queryKeys.posts.discover(),
      queryFn: ({ pageParam }) =>
        unwrap(postService.getDiscover(pageParam, size)),
      initialPageParam: null as string | null,
      getNextPageParam: (last) => (last.hasNext ? last.nextCursor : undefined),
      enabled,
      staleTime: 60_000,
    });

  /** Bài của 1 người dùng, phân trang cursor */
  const useUserPosts = (authorId: string, size = 10) =>
    useInfiniteQuery({
      queryKey: queryKeys.posts.userPosts(authorId),
      queryFn: ({ pageParam }) =>
        unwrap(postService.getUserPosts(authorId, pageParam, size)),
      initialPageParam: null as string | null,
      getNextPageParam: (last) => (last.hasNext ? last.nextCursor : undefined),
      enabled: !!authorId,
    });

  /** Chi tiết 1 bài */
  const usePost = (postId?: string) =>
    useQuery({
      queryKey: queryKeys.posts.detail(postId ?? ""),
      queryFn: () => unwrap(postService.getPostById(postId!)),
      enabled: !!postId,
      retry: false, // 404 = bị xóa / không có quyền
    });

  // ============================================================
  // MUTATIONS
  // ============================================================

  const useCreatePost = () => {
    const qc = useQueryClient();

    return useMutation({
      mutationFn: (payload: PostCreateRequest) =>
        unwrap(postService.createPost(payload)),

      onSuccess: (created) => {
        // Bài mới hiện ở đầu bảng tin và trang cá nhân
        qc.invalidateQueries({ queryKey: queryKeys.posts.feed() });
        qc.invalidateQueries({
          queryKey: queryKeys.posts.userPosts(created.author.userId),
        });
        qc.invalidateQueries({ queryKey: queryKeys.profiles.all }); // postCount
      },
    });
  };

  const useUpdatePost = () => {
    const qc = useQueryClient();

    return useMutation({
      mutationFn: ({
        postId,
        body,
      }: {
        postId: string;
        body: PostUpdateRequest;
      }) => unwrap(postService.updatePost(postId, body)),

      // Thay bài ở mọi nơi đang cache (feed, trang cá nhân, chi tiết)
      onSuccess: (updated) => patchPost(qc, updated.postId, () => updated),
    });
  };

  const useDeletePost = () => {
    const qc = useQueryClient();

    return useMutation({
      mutationFn: (postId: string) => postService.deletePost(postId),

      onMutate: async (postId) => {
        await qc.cancelQueries({ queryKey: queryKeys.posts.all });
        const snap = snapshot(qc, queryKeys.posts.all);
        removePost(qc, postId); // biến mất ngay
        return { snap };
      },

      onError: (_e, _id, ctx) => restore(qc, ctx?.snap),

      onSettled: () =>
        qc.invalidateQueries({ queryKey: queryKeys.profiles.all }),
    });
  };

  /** Bấm là đổi ngay, lỗi thì trả lại. Không gọi lại feed (tránh nhảy danh sách). */
  const useReactToPost = () => {
    const qc = useQueryClient();

    return useMutation({
      mutationFn: ({
        postId,
        payload,
      }: {
        postId: string;
        payload: ReactionRequest;
      }) => postService.reactToPost(postId, payload),

      onMutate: async ({ postId, payload }) => {
        await qc.cancelQueries({ queryKey: queryKeys.posts.all });
        const snap = snapshot(qc, queryKeys.posts.all);
        patchPost(qc, postId, (p) => applyReaction(p, payload.type));
        return { snap };
      },

      onError: (_e, _v, ctx) => restore(qc, ctx?.snap),

      onSuccess: (res, { postId }) => {
        const d = res.data;
        if (!d) return;
        patchPost(qc, postId, (p) => ({
          ...p,
          currentUserReaction: d.currentUserReaction,
          totalReactions: d.totalReactions,
          topReactions: topFromCounts(d.reactionCounts),
        }));
      },
    });
  };

  // ============================================================
  // UPLOAD NHIỀU ẢNH/VIDEO
  // ============================================================

  /** Upload lần lượt, có % từng file; media có sẵn (khi sửa bài) thì giữ nguyên. */
  const useUploadMedia = () => {
    const [progress, setProgress] = useState<Record<string, number>>({});
    const [uploading, setUploading] = useState(false);
    const abortRef = useRef<AbortController | null>(null);

    const upload = async (
      drafts: MediaDraft[],
    ): Promise<PostMediaRequest[]> => {
      const controller = new AbortController();
      abortRef.current = controller;
      setUploading(true);
      setProgress({});

      try {
        const out: PostMediaRequest[] = [];

        for (const d of drafts) {
          if (d.fileId) {
            out.push({ fileId: d.fileId, type: d.kind });
            continue;
          }
          if (!d.file) continue;

          const uploaded = await fileService.upload(d.file, {
            signal: controller.signal,
            onProgress: (pct) => setProgress((s) => ({ ...s, [d.key]: pct })),
          });
          out.push({ fileId: uploaded.fileId, type: d.kind });
        }

        return out;
      } finally {
        setUploading(false);
        abortRef.current = null;
      }
    };

    return {
      upload,
      progress,
      uploading,
      cancel: () => abortRef.current?.abort(),
    };
  };

  return {
    useFeed,
    useUserPosts,
    usePost,
    useCreatePost,
    useUpdatePost,
    useDeletePost,
    useReactToPost,
    useUploadMedia,
    useDiscover
  };
};
