import {
  useInfiniteQuery,
  useMutation,
  useQuery,
  useQueryClient,
  type QueryClient,
} from "@tanstack/react-query";

import type { ApiClient } from "../api/api-client";
import { queryKeys } from "../constants/queryKeys";
import { isInfinite, restore, snapshot } from "../query/postCache";
import { createRelationshipService } from "../services/relationship.service";
import type { RelationList, UserCard } from "../types/relationship";

/** Bỏ 1 người khỏi các danh sách (bấm là biến mất ngay). */
function removeFromLists(qc: QueryClient, userId: string, kinds: RelationList[]) {
  for (const kind of kinds) {
    qc.setQueriesData({ queryKey: queryKeys.relationships.list(kind) }, (old: unknown) => {
      if (!isInfinite(old)) return old;
      return {
        ...old,
        pages: old.pages.map((pg) => ({
          ...pg,
          content: ((pg.content as UserCard[]) ?? []).filter((u) => u.userId !== userId),
        })),
      };
    });
  }
  qc.setQueryData<UserCard[]>(queryKeys.relationships.suggestions(), (old) =>
    old?.filter((u) => u.userId !== userId),
  );
}

/** Sau mọi thay đổi quan hệ: làm mới trạng thái, các danh sách, hồ sơ (số đếm). */
function refreshAfter(qc: QueryClient, userId: string) {
  qc.invalidateQueries({ queryKey: queryKeys.relationships.detail(userId) });
  qc.invalidateQueries({ queryKey: queryKeys.relationships.lists() });
  qc.invalidateQueries({ queryKey: queryKeys.profiles.all });
}

export const createRelationshipHooks = (client: ApiClient) => {
  const service = createRelationshipService(client);

  // ============================================================
  // QUERIES
  // ============================================================

  const useRelationship = (targetUserId?: string) =>
    useQuery({
      queryKey: queryKeys.relationships.detail(targetUserId ?? ""),
      queryFn: () => service.getRelationship(targetUserId!),
      enabled: !!targetUserId,
    });

  /** Danh sách: bạn bè, lời mời nhận/gửi, follower/following, đã chặn */
  const useRelationList = (kind: RelationList, size = 20) =>
    useInfiniteQuery({
      queryKey: queryKeys.relationships.list(kind),
      queryFn: ({ pageParam }) => service.getList(kind, pageParam, size),
      initialPageParam: 0,
      getNextPageParam: (last) => (last.last ? undefined : last.number + 1),
    });

  const useSuggestions = (limit = 20) =>
    useQuery({
      queryKey: queryKeys.relationships.suggestions(),
      queryFn: () => service.getSuggestions(limit),
      staleTime: 60_000,
    });

  // ============================================================
  // MUTATIONS: bỏ khỏi danh sách ngay, lỗi thì trả lại
  // ============================================================

  const makeMutation = (
    fn: (userId: string) => Promise<unknown>,
    removeFrom: RelationList[] = [],
  ) => () => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: (userId: string) => fn(userId),
      onMutate: async (userId) => {
        await qc.cancelQueries({ queryKey: queryKeys.relationships.all });
        const snap = snapshot(qc, queryKeys.relationships.all);
        removeFromLists(qc, userId, removeFrom);
        return { snap };
      },
      onError: (_e, _id, ctx) => restore(qc, ctx?.snap),
      onSettled: (_r, _e, userId) => refreshAfter(qc, userId),
    });
  };

  const useSendFriendRequest = makeMutation(service.sendFriendRequest);
  const useAcceptFriendRequest = makeMutation(service.acceptFriendRequest, ["received"]);
  const useRejectFriendRequest = makeMutation(service.rejectFriendRequest, ["received"]);
  const useCancelFriendRequest = makeMutation(service.cancelFriendRequest, ["sent"]);
  const useUnfriend = makeMutation(service.unfriend, ["friends"]);
  const useFollow = makeMutation(service.follow);
  const useUnfollow = makeMutation(service.unfollow, ["following"]);
  const useUnblock = makeMutation(service.unblock, ["blocked"]);

  /** Chặn: bỏ khỏi mọi danh sách + làm mới bảng tin (bài của họ phải biến mất) */
  const useBlock = () => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: (userId: string) => service.block(userId),
      onMutate: async (userId) => {
        await qc.cancelQueries({ queryKey: queryKeys.relationships.all });
        const snap = snapshot(qc, queryKeys.relationships.all);
        removeFromLists(qc, userId, ["friends", "received", "sent", "followers", "following"]);
        return { snap };
      },
      onError: (_e, _id, ctx) => restore(qc, ctx?.snap),
      onSettled: (_r, _e, userId) => {
        refreshAfter(qc, userId);
        qc.invalidateQueries({ queryKey: queryKeys.posts.all });
      },
    });
  };

  /** Gom các mutation để component chỉ cần gọi 1 hook */
  const useRelationshipActions = () => ({
    send: useSendFriendRequest(),
    accept: useAcceptFriendRequest(),
    reject: useRejectFriendRequest(),
    cancel: useCancelFriendRequest(),
    unfriend: useUnfriend(),
    follow: useFollow(),
    unfollow: useUnfollow(),
    block: useBlock(),
    unblock: useUnblock(),
  });

  return {
    useRelationship,
    useRelationList,
    useSuggestions,
    useSendFriendRequest,
    useAcceptFriendRequest,
    useRejectFriendRequest,
    useCancelFriendRequest,
    useUnfriend,
    useFollow,
    useUnfollow,
    useBlock,
    useUnblock,
    useRelationshipActions,
  };
};