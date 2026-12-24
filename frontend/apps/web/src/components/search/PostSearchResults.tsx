import { useInfiniteScroll } from "@social/shared";

import { library } from "../../api/client";
import { PostCard } from "../post/PostCard";
import { PostSkeleton } from "../post/PostSkeleton";

/** Kết quả tìm bài theo nội dung (Postgres full-text, gõ không dấu vẫn ra) */
export function PostSearchResults({ keyword, limit }: { keyword: string; limit?: number }) {
  const q = library.useSearchPosts(keyword, limit ?? 10);
  const loadMoreRef = useInfiniteScroll({
    hasNextPage: !limit && !!q.hasNextPage,
    isFetchingNextPage: q.isFetchingNextPage,
    fetchNextPage: q.fetchNextPage,
  });

  const posts = q.data?.pages.flatMap((p) => p.items) ?? [];
  const shown = limit ? posts.slice(0, limit) : posts;

  if (!keyword.trim()) return null;

  if (q.isLoading) {
    return (
      <div className="space-y-3">
        <PostSkeleton />
      </div>
    );
  }

  if (q.isError) {
    return <p className="bg-white rounded-xl shadow-sm p-4 text-sm text-red-600">Không tìm được bài viết. Thử lại sau.</p>;
  }

  if (shown.length === 0) {
    return (
      <p className="bg-white rounded-xl shadow-sm p-4 text-sm text-gray-500">
        Không có bài viết nào chứa “{keyword}”. Thử từ khoá ngắn hơn hoặc khác đi.
      </p>
    );
  }

  return (
    <div className="space-y-3">
      {shown.map((p) => (
        <PostCard key={p.postId} post={p} />
      ))}
      {!limit && <div ref={loadMoreRef} className="h-6" />}
      {q.isFetchingNextPage && <PostSkeleton count={1} withImage={false} />}
    </div>
  );
}
