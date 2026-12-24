import { useState } from "react";
import { Link } from "react-router-dom";
import { Bookmark } from "lucide-react";
import { useInfiniteScroll } from "@social/shared";

import { library } from "../api/client";
import { PostCard } from "../components/post/PostCard";
import { PostSkeleton } from "../components/post/PostSkeleton";
import { Navbar } from "../components/ui/Navbar";

export function SavedPostsPage() {
  const [activeTab, setActiveTab] = useState("");
  const q = library.useSavedPosts();
  const loadMoreRef = useInfiniteScroll({
    hasNextPage: !!q.hasNextPage,
    isFetchingNextPage: q.isFetchingNextPage,
    fetchNextPage: q.fetchNextPage,
  });

  // Bỏ lưu ngay trên trang này thì ẩn luôn (cache đã đổi savedByMe trước khi tải lại)
  const posts = (q.data?.pages.flatMap((p) => p.items) ?? []).filter((p) => p.savedByMe !== false);

  return (
    <div className="min-h-screen bg-[#f0f2f5]">
      <Navbar activeTab={activeTab} setActiveTab={setActiveTab} />

      <main className="max-w-2xl mx-auto px-3 py-4 space-y-3">
        <header className="flex items-center gap-3 px-1 pb-1">
          <span className="flex h-10 w-10 items-center justify-center rounded-full bg-purple-50 text-purple-600">
            <Bookmark className="h-5 w-5" />
          </span>
          <div>
            <h1 className="text-xl font-bold text-gray-900">Đã lưu</h1>
            <p className="text-sm text-gray-500">Chỉ mình bạn thấy danh sách này.</p>
          </div>
        </header>

        {q.isLoading && <PostSkeleton />}

        {q.isError && (
          <div className="bg-white rounded-xl shadow-sm p-6 text-center text-sm text-gray-600">
            Không tải được bài đã lưu.{" "}
            <button type="button" onClick={() => q.refetch()} className="font-semibold text-teal-700 hover:underline">
              Thử lại
            </button>
          </div>
        )}

        {!q.isLoading && !q.isError && posts.length === 0 && (
          <div className="bg-white rounded-xl shadow-sm p-8 text-center space-y-2">
            <p className="font-semibold text-gray-800">Bạn chưa lưu bài viết nào</p>
            <p className="text-sm text-gray-500">Bấm dấu ba chấm trên một bài viết rồi chọn “Lưu bài viết” để xem lại sau.</p>
            <Link to="/home" className="inline-block text-sm font-semibold text-teal-700 hover:underline">
              Về bảng tin
            </Link>
          </div>
        )}

        {posts.map((p) => (
          <PostCard key={p.postId} post={p} />
        ))}

        <div ref={loadMoreRef} className="h-6" />
        {q.isFetchingNextPage && <PostSkeleton count={1} withImage={false} />}
      </main>
    </div>
  );
}
