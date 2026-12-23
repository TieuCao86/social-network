import type { ApiClient } from "../api/api-client";
import type { ApiResponse, PageResponse, CursorPage } from "../types/api";
import type {
  PostResponse,
  PostCreateRequest,
  ReactionRequest,
  ReactionResponse,
  ReactionUserResponse,
  ReactionType,
  PostUpdateRequest,
} from "../types/post";

export const createPostService = (client: ApiClient) => ({
  // ============================================================
  // POSTS
  // ============================================================

  // GET /api/posts/feed
  getFeed: (cursor?: string | null, size = 10) =>
    client.get<CursorPage<PostResponse>>("/api/posts/feed", {
      params: { cursor: cursor ?? undefined, size },
    }),

  // GET /api/posts/discover: bài công khai đang được quan tâm, ngoài bạn bè/người đang theo dõi
  getDiscover: (cursor?: string | null, size = 10) =>
    client.get<CursorPage<PostResponse>>("/api/posts/discover", {
      params: { cursor: cursor ?? undefined, size },
    }),

  getUserPosts: (authorId: string, cursor?: string | null, size = 10) =>
    client.get<CursorPage<PostResponse>>(`/api/posts/user/${authorId}`, {
      params: { cursor: cursor ?? undefined, size },
    }),

  updatePost: (postId: string, body: PostUpdateRequest) =>
    client.put<PostResponse>(`/api/posts/${postId}`, body),

  // GET /api/posts/{id}
  getPostById: async (postId: string): Promise<ApiResponse<PostResponse>> => {
    return client.get<PostResponse>(`/api/posts/${postId}`);
  },

  // POST /api/posts
  createPost: async (
    payload: PostCreateRequest,
  ): Promise<ApiResponse<PostResponse>> => {
    return client.post<PostResponse>("/api/posts", payload);
  },

  // DELETE /api/posts/{id}
  deletePost: async (postId: string): Promise<ApiResponse<void>> => {
    return client.delete<void>(`/api/posts/${postId}`);
  },

  // ============================================================
  // REACTIONS
  // ============================================================

  // POST /api/posts/{id}/reactions
  reactToPost: async (
    postId: string,
    payload: ReactionRequest,
  ): Promise<ApiResponse<ReactionResponse>> => {
    return client.post<ReactionResponse>(
      `/api/posts/${postId}/reactions`,
      payload,
    );
  },

  // GET /api/posts/{id}/reactions
  getPostReactions: async (
    postId: string,
    type?: ReactionType,
    page = 0,
    size = 20,
  ): Promise<ApiResponse<PageResponse<ReactionUserResponse>>> => {
    return client.get<PageResponse<ReactionUserResponse>>(
      `/api/posts/${postId}/reactions`,
      {
        params: {
          page,
          size,
          ...(type ? { type } : {}),
        },
      },
    );
  },
});
