import { useState } from "react";
import { Link, useParams } from "react-router-dom";

import { post } from "../api/client";
import { PostCard } from "../components/post/PostCard";
import { Navbar } from "../components/ui/Navbar";

export function PostDetailPage() {
  const [activeTab, setActiveTab] = useState("home");
  const { id } = useParams<{ id: string }>();
  const { data, isLoading, isError } = post.usePost(id);

  return (
    <div className="min-h-screen bg-slate-100">
      <Navbar activeTab={activeTab} setActiveTab={setActiveTab} />

      <main className="max-w-2xl mx-auto p-4">
        {isLoading && <div className="bg-white rounded-xl p-6 text-center text-sm text-gray-500">Đang tải bài viết...</div>}

        {isError && (
          <div className="bg-white rounded-xl p-8 text-center space-y-2">
            <p className="font-semibold text-gray-800">Bài viết không tồn tại hoặc bạn không có quyền xem.</p>
            <Link to="/home" className="text-teal-600 text-sm hover:underline">Về bảng tin</Link>
          </div>
        )}

        {data && <PostCard post={data} defaultShowComments />}
      </main>
    </div>
  );
}