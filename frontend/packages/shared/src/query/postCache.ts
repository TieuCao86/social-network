import type { InfiniteData, QueryClient, QueryKey } from "@tanstack/react-query";

import { queryKeys } from "../constants/queryKeys";
import type { CursorPage, PostResponse, ReactionType } from "../types";

type Snapshot = [QueryKey, unknown][];

const isInfinite = (d: unknown): d is InfiniteData<{ items?: unknown[]; content?: unknown[] }> =>
  !!d && typeof d === "object" && Array.isArray((d as InfiniteData<unknown>).pages);

/** Sửa 1 bài ở MỌI nơi đang cache: feed, trang cá nhân, trang chi tiết. */
export function patchPost(qc: QueryClient, postId: string, patch: (p: PostResponse) => PostResponse) {
  qc.setQueriesData({ queryKey: queryKeys.posts.all }, (old: unknown) => {
    if (!old) return old;

    if (isInfinite(old)) {
      return {
        ...old,
        pages: old.pages.map((pg) => {
          const page = pg as CursorPage<PostResponse>;
          return { ...page, items: page.items.map((p) => (p.postId === postId ? patch(p) : p)) };
        }),
      };
    }

    const single = old as PostResponse;
    return single.postId === postId ? patch(single) : old;
  });
}

export function removePost(qc: QueryClient, postId: string) {
  qc.setQueriesData({ queryKey: queryKeys.posts.all }, (old: unknown) => {
    if (!isInfinite(old)) return old;
    return {
      ...old,
      pages: old.pages.map((pg) => {
        const page = pg as CursorPage<PostResponse>;
        return { ...page, items: page.items.filter((p) => p.postId !== postId) };
      }),
    };
  });
}

export const snapshot = (qc: QueryClient, key: QueryKey): Snapshot => qc.getQueriesData({ queryKey: key });

export const restore = (qc: QueryClient, snap?: Snapshot) =>
  snap?.forEach(([key, data]) => qc.setQueryData(key, data));

/** Đổi cảm xúc (giống logic trên giao diện): bấm lại cùng loại thì bỏ. */
export function applyReaction(p: PostResponse, type: ReactionType): PostResponse {
  const prev = p.currentUserReaction;
  const removing = prev === type;
  const next = removing ? null : type;

  let total = p.totalReactions;
  if (removing) total = Math.max(0, total - 1);
  else if (!prev) total += 1;

  let top = p.topReactions ?? [];
  if (next && !top.includes(next) && top.length < 3) top = [...top, next];
  if (total === 0) top = [];

  return { ...p, currentUserReaction: next, totalReactions: total, topReactions: top };
}

export const topFromCounts = (counts?: Partial<Record<ReactionType, number>>) =>
  Object.entries(counts ?? {})
    .filter(([, n]) => (n ?? 0) > 0)
    .sort((a, b) => (b[1] ?? 0) - (a[1] ?? 0))
    .slice(0, 3)
    .map(([t]) => t as ReactionType);

export { isInfinite };