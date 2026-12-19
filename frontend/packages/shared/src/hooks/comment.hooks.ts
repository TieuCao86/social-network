import {
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
  type QueryClient,
  type QueryKey,
} from "@tanstack/react-query";

import type { ApiClient } from "../api/api-client";
import { queryKeys } from "../constants/queryKeys";
import { isInfinite, patchPost, restore, snapshot } from "../query/postCache";
import { createCommentService } from "../services/comment.service";
import type {
  CommentCreateRequest,
  CommentResponse,
  CommentUpdateRequest,
} from "../types/comment";
import type { UserResponse } from "../types/user";

/** Comment đang gửi (chưa có id thật từ server). */
export type PendingComment = CommentResponse & { pending?: boolean };

/** Sửa mọi comment trong các danh sách (infinite, Page) khớp queryKey. */
function mapComments(
  qc: QueryClient,
  key: QueryKey,
  fn: (list: CommentResponse[], pageIndex: number) => CommentResponse[],
) {
  qc.setQueriesData({ queryKey: key }, (old: unknown) => {
    if (!isInfinite(old)) return old; // bỏ qua query đếm (number)
    return {
      ...old,
      pages: old.pages.map((pg, i) => ({
        ...pg,
        content: fn((pg.content as CommentResponse[]) ?? [], i),
      })),
    };
  });
}

export const createCommentHooks = (client: ApiClient) => {
  const commentService = createCommentService(client);

  // ============================================================
  // QUERIES
  // ============================================================

  const useInfiniteComments = (postId: string, size = 10) =>
    useInfiniteQuery({
      queryKey: queryKeys.comments.byPost(postId),
      enabled: !!postId,
      initialPageParam: 0,
      queryFn: async ({ pageParam }) => {
        const res = await commentService.getComments(postId, pageParam, size);
        if (!res.success || !res.data) {
          throw new Error(res.message || "Không lấy được danh sách bình luận");
        }
        return res.data;
      },
      getNextPageParam: (last) => (last.last ? undefined : last.number + 1),
    });

  const useInfiniteReplies = (commentId: string, size = 10, enabled = true) =>
    useInfiniteQuery({
      queryKey: queryKeys.comments.replies(commentId),
      enabled: !!commentId && enabled, // chỉ tải khi người dùng bấm "Xem phản hồi"
      initialPageParam: 0,
      queryFn: async ({ pageParam }) => {
        const res = await commentService.getReplies(commentId, pageParam, size);
        if (!res.success || !res.data) {
          throw new Error(res.message || "Không lấy được danh sách phản hồi");
        }
        return res.data;
      },
      getNextPageParam: (last) => (last.last ? undefined : last.number + 1),
    });

  const useCountComments = (postId: string) =>
    useQuery({
      queryKey: queryKeys.comments.countByPost(postId),
      enabled: !!postId,
      queryFn: async () => {
        const res = await commentService.countComments(postId);
        if (!res.success) throw new Error(res.message || "Không đếm được số bình luận");
        return res.data ?? 0;
      },
    });

  const useCountReplies = (commentId: string) =>
    useQuery({
      queryKey: queryKeys.comments.countReplies(commentId),
      enabled: !!commentId,
      queryFn: async () => {
        const res = await commentService.countReplies(commentId);
        if (!res.success) throw new Error(res.message || "Không đếm được số phản hồi");
        return res.data ?? 0;
      },
    });

  // ============================================================
  // CREATE (optimistic)
  // ============================================================

  const useCreateComment = () => {
    const qc = useQueryClient();

    return useMutation({
      mutationFn: ({ postId, payload }: { postId: string; payload: CommentCreateRequest }) =>
        commentService.createComment(postId, payload),

      onMutate: async ({ postId, payload }) => {
        const parentId = payload.parentId ?? null;
        const listKey = parentId
          ? queryKeys.comments.replies(parentId)
          : queryKeys.comments.byPost(postId);
        const rootKey = queryKeys.comments.byPost(postId);

        await qc.cancelQueries({ queryKey: listKey });

        const snapList = snapshot(qc, listKey);
        const snapRoots = parentId ? snapshot(qc, rootKey) : undefined;
        const snapPosts = snapshot(qc, queryKeys.posts.all);

        const me = qc.getQueryData<UserResponse>(queryKeys.auth.me());
        const now = new Date().toISOString();

        const temp: PendingComment = {
          commentId: `temp-${Date.now()}`,
          postId,
          parentId,
          content: payload.content ?? null,
          status: "ACTIVE",
          mediaList: [],
          replyCount: 0,
          createdAt: now,
          updatedAt: now,
          author: {
            userId: me?.userId ?? "",
            username: me?.username ?? "",
            fullName: me?.fullName ?? null,
            avatarFileId: me?.avatarFileId ?? null,
          },
          pending: true,
        };

        // 1. Hiện ngay ở đầu trang đầu tiên
        mapComments(qc, listKey, (list, i) => (i === 0 ? [temp, ...list] : list));

        // 2. Số bình luận của bài +1 (feed, trang cá nhân, chi tiết)
        patchPost(qc, postId, (p) => ({ ...p, commentCount: p.commentCount + 1 }));

        // 3. Trả lời → replyCount của comment cha +1
        if (parentId) {
          mapComments(qc, rootKey, (list) =>
            list.map((c) => (c.commentId === parentId ? { ...c, replyCount: c.replyCount + 1 } : c)),
          );
        }

        return { listKey, tempId: temp.commentId, snapList, snapRoots, snapPosts };
      },

      onError: (_e, _v, ctx) => {
        restore(qc, ctx?.snapList);
        restore(qc, ctx?.snapRoots);
        restore(qc, ctx?.snapPosts);
      },

      // Thay comment tạm bằng comment thật
      onSuccess: (res, _v, ctx) => {
        const real = res.data;
        if (!real || !ctx) return;
        mapComments(qc, ctx.listKey, (list) =>
          list.map((c) => (c.commentId === ctx.tempId ? real : c)),
        );
      },

      onSettled: (_r, _e, { postId, payload }) => {
        qc.invalidateQueries({ queryKey: queryKeys.comments.countByPost(postId), exact: true });
        if (payload.parentId) {
          qc.invalidateQueries({ queryKey: queryKeys.comments.countReplies(payload.parentId), exact: true });
        }
      },
    });
  };

  // ============================================================
  // UPDATE (optimistic)
  // ============================================================

  const useUpdateComment = () => {
    const qc = useQueryClient();

    return useMutation({
      mutationFn: ({ commentId, payload }: { commentId: string; payload: CommentUpdateRequest }) =>
        commentService.updateComment(commentId, payload),

      onMutate: async ({ commentId, payload }) => {
        await qc.cancelQueries({ queryKey: queryKeys.comments.all });
        const snap = snapshot(qc, queryKeys.comments.all);

        mapComments(qc, queryKeys.comments.all, (list) =>
          list.map((c) =>
            c.commentId === commentId
              ? { ...c, content: payload.content ?? c.content, updatedAt: new Date().toISOString() }
              : c,
          ),
        );

        return { snap };
      },

      onError: (_e, _v, ctx) => restore(qc, ctx?.snap),

      onSuccess: (res) => {
        const real = res.data;
        if (!real) return;
        mapComments(qc, queryKeys.comments.all, (list) =>
          list.map((c) => (c.commentId === real.commentId ? real : c)),
        );
      },
    });
  };

  // ============================================================
  // DELETE (optimistic)
  // ============================================================

  const useDeleteComment = () => {
    const qc = useQueryClient();

    return useMutation({
      /** Truyền cả postId và parentId để cập nhật đúng số đếm. */
      mutationFn: ({ commentId }: { commentId: string; postId: string; parentId?: string | null }) =>
        commentService.deleteComment(commentId),

      onMutate: async ({ commentId, postId, parentId }) => {
        await qc.cancelQueries({ queryKey: queryKeys.comments.all });

        const snapComments = snapshot(qc, queryKeys.comments.all);
        const snapPosts = snapshot(qc, queryKeys.posts.all);

        // Số comment biến mất = chính nó + các trả lời (nếu là comment gốc)
        let removed = 1;
        mapComments(qc, queryKeys.comments.all, (list) => {
          const target = list.find((c) => c.commentId === commentId);
          if (target && !target.parentId) removed = 1 + target.replyCount;
          return list.filter((c) => c.commentId !== commentId);
        });

        patchPost(qc, postId, (p) => ({ ...p, commentCount: Math.max(0, p.commentCount - removed) }));

        if (parentId) {
          mapComments(qc, queryKeys.comments.byPost(postId), (list) =>
            list.map((c) =>
              c.commentId === parentId ? { ...c, replyCount: Math.max(0, c.replyCount - 1) } : c,
            ),
          );
        }

        return { snapComments, snapPosts };
      },

      onError: (_e, _v, ctx) => {
        restore(qc, ctx?.snapComments);
        restore(qc, ctx?.snapPosts);
      },

      onSettled: (_r, _e, { postId, parentId }) => {
        qc.invalidateQueries({ queryKey: queryKeys.comments.countByPost(postId), exact: true });
        if (parentId) {
          qc.invalidateQueries({ queryKey: queryKeys.comments.countReplies(parentId), exact: true });
        }
      },
    });
  };

  return {
    useInfiniteComments,
    useInfiniteReplies,
    useCountComments,
    useCountReplies,
    useCreateComment,
    useUpdateComment,
    useDeleteComment,
  };
};