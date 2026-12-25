import type { ApiClient } from "../api/api-client";
import { unwrap, unwrapVoid } from "../api/unwrap";
import type {
  StoryCreateRequest,
  StoryGroupResponse,
  StoryResponse,
  StoryViewerResponse,
} from "../types/story";

export const createStoryService = (client: ApiClient) => ({
  feed: () => unwrap(client.get<StoryGroupResponse[]>("/api/stories/feed"), "Không tải được tin"),

  create: (body: StoryCreateRequest) =>
    unwrap(client.post<StoryResponse>("/api/stories", body), "Không đăng được tin"),

  markViewed: (storyId: string) => unwrapVoid(client.post<null>(`/api/stories/${storyId}/view`)),

  viewers: (storyId: string) =>
    unwrap(client.get<StoryViewerResponse[]>(`/api/stories/${storyId}/viewers`), "Không tải được người xem"),

  remove: (storyId: string) =>
    unwrapVoid(client.delete<null>(`/api/stories/${storyId}`), "Không xoá được tin"),
});
