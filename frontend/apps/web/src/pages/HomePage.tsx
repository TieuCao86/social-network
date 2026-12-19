import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { Bookmark, Image as ImageIcon, Plus, Settings, Smile, Users, Video, X } from "lucide-react";
import { useInfiniteScroll } from "@social/shared";

import { post, profile } from "../api/client";
import { CreatePost } from "../components/post/CreatePost";
import { PostCard } from "../components/post/PostCard";
import { Avatar } from "../components/ui/Avatar";
import { Navbar } from "../components/ui/Navbar";

const CARD = "bg-white rounded-lg shadow-[0_1px_2px_rgba(0,0,0,0.2)]";

// ============================================================
// Ô đăng bài dạng gọn
// ============================================================

function ComposerBar({ onOpen }: { onOpen: () => void }) {
  const { data: me } = profile.useMyProfile();
  const name = me?.fullName || me?.username;
  const firstName = (name || "bạn").split(" ").pop();

  return (
    <div className={`${CARD} px-4 py-3 flex items-center gap-2`}>
      <Link to="/profile" className="shrink-0">
        <Avatar path={me?.avatarUrl} name={name} size={40} />
      </Link>
      <button
        type="button"
        onClick={onOpen}
        className="flex-1 min-w-0 truncate text-left bg-[#f0f2f5] hover:bg-gray-200 rounded-full px-4 py-2.5 text-gray-500 transition"
      >
        {firstName} ơi, bạn đang nghĩ gì thế?
      </button>
      <button type="button" onClick={onOpen} title="Video" className="p-2 rounded-lg hover:bg-gray-100">
        <Video className="w-6 h-6 text-red-500" />
      </button>
      <button type="button" onClick={onOpen} title="Ảnh/video" className="p-2 rounded-lg hover:bg-gray-100">
        <ImageIcon className="w-6 h-6 text-green-500" />
      </button>
      <button type="button" onClick={onOpen} title="Cảm xúc" className="hidden sm:block p-2 rounded-lg hover:bg-gray-100">
        <Smile className="w-6 h-6 text-yellow-500" />
      </button>
    </div>
  );
}

// ============================================================
// Hàng "Tạo tin" (chưa có API tin → chỉ thẻ của mình)
// ============================================================

function StoriesRow() {
  const { data: me } = profile.useMyProfile();
  const name = me?.fullName || me?.username;

  return (
    <div className="flex gap-2 overflow-x-auto">
      <button
        type="button"
        onClick={() => alert("Tin: tính năng sắp có.")}
        className={`${CARD} w-[112px] h-[200px] shrink-0 overflow-hidden flex flex-col group`}
      >
        <div className="flex-1 w-full bg-teal-50 flex items-center justify-center overflow-hidden">
          <div className="group-hover:scale-105 transition">
            <Avatar path={me?.avatarUrl} name={name} size={72} />
          </div>
        </div>
        <div className="relative h-14 w-full bg-white flex items-end justify-center pb-2">
          <span className="absolute -top-4 left-1/2 -translate-x-1/2 w-8 h-8 rounded-full bg-teal-600 border-4 border-white flex items-center justify-center">
            <Plus className="w-4 h-4 text-white" />
          </span>
          <span className="text-xs font-semibold text-gray-800">Tạo tin</span>
        </div>
      </button>
    </div>
  );
}

// ============================================================
// Hộp soạn bài (modal)
// ============================================================

function ComposerModal({ onClose }: { onClose: () => void }) {
  // Esc để đóng + khóa cuộn trang phía sau
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && onClose();
    document.addEventListener("keydown", onKey);
    const prev = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => {
      document.removeEventListener("keydown", onKey);
      document.body.style.overflow = prev;
    };
  }, [onClose]);

  return (
    <div className="fixed inset-0 z-50 bg-white/70 flex items-center justify-center p-4" onClick={onClose}>
      <div className="w-full max-w-[500px] relative" onClick={(e) => e.stopPropagation()}>
        <div className="bg-white rounded-t-lg border-b border-gray-200 py-4 text-center relative shadow-[0_1px_2px_rgba(0,0,0,0.2)]">
          <h2 className="text-xl font-bold text-gray-900">Tạo bài viết</h2>
          <button
            type="button"
            onClick={onClose}
            aria-label="Đóng"
            className="absolute right-3 top-1/2 -translate-y-1/2 w-9 h-9 rounded-full bg-gray-200 hover:bg-gray-300 flex items-center justify-center"
          >
            <X className="w-5 h-5 text-gray-600" />
          </button>
        </div>
        <div className="[&>div]:rounded-t-none">
          <CreatePost onDone={onClose} />
        </div>
      </div>
    </div>
  );
}

// ============================================================
// TRANG CHỦ
// ============================================================

export function HomePage() {
  const [activeTab, setActiveTab] = useState("home");
  const [composerOpen, setComposerOpen] = useState(false);
  const { data: me } = profile.useMyProfile();

  const { data, isLoading, isError, fetchNextPage, hasNextPage, isFetchingNextPage } = post.useFeed();

  const loadMoreRef = useInfiniteScroll({
    fetchNextPage,
    hasNextPage: !!hasNextPage,
    isFetchingNextPage,
  });

  const posts = data?.pages.flatMap((page) => page.items) ?? [];
  const myName = me?.fullName || me?.username;

  const shortcuts = [
    { to: "/profile", label: myName || "Trang cá nhân", icon: <Avatar path={me?.avatarUrl} name={myName} size={36} /> },
    { to: "/search", label: "Tìm bạn bè", icon: <Users className="w-9 h-9 p-1.5 rounded-full bg-teal-50 text-teal-600" /> },
    { to: "/saved", label: "Đã lưu", icon: <Bookmark className="w-9 h-9 p-1.5 rounded-full bg-purple-50 text-purple-600" />, soon: true },
    { to: "/settings", label: "Cài đặt", icon: <Settings className="w-9 h-9 p-1.5 rounded-full bg-gray-200 text-gray-700" /> },
  ];

  return (
    <div className="min-h-screen w-full bg-[#f0f2f5] flex flex-col text-gray-800">
      <Navbar activeTab={activeTab} setActiveTab={setActiveTab} />

      <div className="flex-1 w-full grid grid-cols-1 lg:grid-cols-[280px_1fr] xl:grid-cols-[360px_1fr_360px] gap-6 px-0 lg:px-4 pt-4">
        {/* Cột trái */}
        <aside className="hidden lg:block">
          <nav className="sticky top-20 space-y-0.5 text-[15px]">
            {shortcuts.map((s) =>
              s.soon ? (
                <button
                  key={s.to}
                  type="button"
                  onClick={() => alert(`${s.label}: tính năng sắp có.`)}
                  className="w-full flex items-center gap-3 px-2 py-2 rounded-lg hover:bg-gray-200 transition font-medium text-left"
                >
                  {s.icon}
                  <span className="truncate">{s.label}</span>
                </button>
              ) : (
                <Link
                  key={s.to}
                  to={s.to}
                  className="flex items-center gap-3 px-2 py-2 rounded-lg hover:bg-gray-200 transition font-medium"
                >
                  {s.icon}
                  <span className="truncate">{s.label}</span>
                </Link>
              ),
            )}

            <hr className="border-gray-300 my-3 mx-2" />
            <p className="px-2 text-xs text-gray-500">Quyền riêng tư · Điều khoản · ConnectHub © 2026</p>
          </nav>
        </aside>

        {/* Bảng tin */}
        <main className="w-full max-w-[680px] mx-auto space-y-4 pb-10">
          <ComposerBar onOpen={() => setComposerOpen(true)} />
          <StoriesRow />

          {isLoading && <div className={`${CARD} p-6 text-center text-sm text-gray-500`}>Đang tải bảng tin...</div>}
          {isError && <div className={`${CARD} p-6 text-center text-sm text-red-500`}>Không thể tải bảng tin.</div>}
          {!isLoading && !isError && posts.length === 0 && (
            <div className={`${CARD} p-6 text-center text-sm text-gray-500`}>
              Chưa có bài viết nào. Hãy kết bạn, theo dõi ai đó hoặc đăng bài đầu tiên!
            </div>
          )}

          {posts.map((p) => (
            <PostCard key={p.postId} post={p} />
          ))}

          <div ref={loadMoreRef} className="py-4 text-center text-sm">
            {isFetchingNextPage && <p className="text-gray-500">Đang tải thêm bài viết...</p>}
            {!hasNextPage && posts.length > 0 && <p className="text-gray-400">Bạn đã xem hết bài viết.</p>}
          </div>
        </main>

        {/* Cột phải: để dành cho "Người liên hệ" khi có API danh sách bạn bè */}
        <aside className="hidden xl:block" />
      </div>

      {composerOpen && <ComposerModal onClose={() => setComposerOpen(false)} />}
    </div>
  );
}