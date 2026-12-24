import type { ApiClient } from "../api/api-client";
import type { CursorPage } from "../types/api";
import type { PostResponse } from "../types/post";

/** Lưu bài và tìm bài */
export const createLibraryService = (client: ApiClient) => ({
  save: (postId: string) => client.put<null>(`/api/posts/${postId}/save`),

  unsave: (postId: string) => client.delete<null>(`/api/posts/${postId}/save`),

  getSaved: (cursor?: string | null, size = 10) =>
    client.get<CursorPage<PostResponse>>("/api/posts/saved", {
      params: { cursor: cursor ?? undefined, size },
    }),

  /** Full-text search; cursor là offset của trang sau */
  search: (q: string, cursor?: string | null, size = 10) =>
    client.get<CursorPage<PostResponse>>("/api/posts/search", {
      params: { q, cursor: cursor ?? undefined, size },
    }),
});
