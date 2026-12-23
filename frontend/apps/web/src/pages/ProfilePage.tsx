import { useState } from "react";
import { Link, useParams, useSearchParams } from "react-router-dom";
import {
  Plus,
  Pencil,
  MoreHorizontal,
  Home,
  Globe,
  Cake,
  Briefcase,
  GraduationCap,
  Video,
  Image as ImageIcon,
  Flag,
  Sliders,
  Settings,
} from "lucide-react";
import { useInfiniteScroll } from "@social/shared";

import { auth, post, profile } from "../api/client";
import { Avatar } from "../components/ui/Avatar";
import { PostCard } from "../components/post/PostCard";
import { Navbar } from "../components/ui/Navbar";
import { ProfileCover } from "../components/profile/ProfileCover";
import { ChangeImageButton } from "../components/profile/ChangeImageButton";
import { EditProfileModal } from "../components/profile/EditProfileModal";
import { ProfileRelationButtons } from "../components/profile/ProfileRelationButtons";
import {
  ProfileSubNav,
  type ProfileSection,
} from "../components/profile/ProfileSubNav";
import { ProfileFriendsSection } from "../components/profile/friends/ProfileFriendsSection";

export function ProfilePage() {
  const [activeTab, setActiveTab] = useState("");
  const [editing, setEditing] = useState(false);

  const { userId } = useParams<{ userId: string }>();

  // Mục đang xem nằm trên URL (?sk=friends) để F5, Back và chia sẻ link vẫn đúng
  const [searchParams, setSearchParams] = useSearchParams();
  const section: ProfileSection =
    searchParams.get("sk") === "friends" ? "friends" : "all";
  const goTo = (next: ProfileSection) =>
    setSearchParams(next === "all" ? {} : { sk: next });

  const { data: currentUser } = auth.useMe();

  // Mở /profile/<id của chính mình> thì cũng coi là trang của mình
  const viewingOther = !!userId && userId !== currentUser?.userId;

  // ===== Dữ liệu hồ sơ: 1 lần gọi có đủ avatar, cover, số đếm =====
  const mine = profile.useMyProfile();
  const other = profile.useProfile(viewingOther ? userId : undefined);
  const { data: p, isLoading, isError } = viewingOther ? other : mine;

  // ===== Bài viết =====
  const {
    data: postsData,
    isLoading: postsLoading,
    fetchNextPage,
    hasNextPage,
    isFetchingNextPage,
  } = post.useUserPosts(p?.userId ?? "");

  const loadMoreRef = useInfiniteScroll({
    fetchNextPage,
    hasNextPage: !!hasNextPage,
    isFetchingNextPage,
  });

  const posts = postsData?.pages.flatMap((page) => page.items) ?? [];

  // ===== Return sớm: PHẢI đặt sau tất cả hook =====
  if (isLoading) {
    return (
      <div className="min-h-screen bg-slate-100">
        <Navbar activeTab={activeTab} setActiveTab={setActiveTab} />
        <div className="p-8 text-center text-gray-500">
          Đang tải trang cá nhân...
        </div>
      </div>
    );
  }

  if (isError || !p) {
    return (
      <div className="min-h-screen bg-slate-100">
        <Navbar activeTab={activeTab} setActiveTab={setActiveTab} />
        <div className="p-8 text-center text-gray-600">
          Không tìm thấy người dùng hoặc bạn không có quyền xem trang này.
        </div>
      </div>
    );
  }

  const displayName = p.fullName || p.username;

  /** Trang của mình: số đếm bấm được, mở đúng tab trong /friends */
  const countLink = (to: string, text: string) =>
    p.self ? (
      <Link to={to} className="hover:underline">
        {text}
      </Link>
    ) : (
      <span>{text}</span>
    );

  return (
    <div className="min-h-screen w-full bg-slate-100 flex flex-col text-gray-800 relative">
      <Navbar activeTab={activeTab} setActiveTab={setActiveTab} />

      <div className="flex-1 w-full max-w-5xl mx-auto bg-white shadow min-h-screen">
        {/* Cover */}
        <ProfileCover coverUrl={p.coverUrl} editable={p.self} />

        {/* Profile Info Header */}
        <div className="px-4 md:px-8 pb-4 border-b border-gray-200">
          <div className="flex flex-col md:flex-row items-center md:items-end justify-between -mt-16 mb-4">
            <div className="flex flex-col md:flex-row items-center md:items-end space-y-4 md:space-y-0 md:space-x-6">
              <div className="relative">
                <div className="rounded-full border-4 border-white shadow-lg bg-white">
                  <Avatar path={p.avatarUrl} name={displayName} size={152} />
                </div>
                {p.self && (
                  <div className="absolute bottom-2 right-0">
                    <ChangeImageButton kind="avatar" />
                  </div>
                )}
              </div>

              <div className="text-center md:text-left mb-2">
                <h1 className="text-2xl font-bold text-gray-900">
                  {displayName}
                </h1>

                <p className="text-gray-600 text-sm font-semibold">
                  <button
                    type="button"
                    onClick={() => goTo("friends")}
                    className="hover:underline focus-visible:rounded focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-teal-500"
                  >
                    {p.friendCount} người bạn
                  </button>{" "}
                  ·{" "}
                  {countLink(
                    "/friends/followers",
                    `${p.followerCount} người theo dõi`,
                  )}{" "}
                  ·{" "}
                  {countLink(
                    "/friends/following",
                    `${p.followingCount} đang theo dõi`,
                  )}
                </p>

                {p.bio && <p className="text-gray-600 text-sm mt-1">{p.bio}</p>}
              </div>
            </div>

            {/* Action Buttons */}
            <div className="flex space-x-2 mt-4 md:mt-0">
              {!p.self ? (
                <ProfileRelationButtons userId={p.userId} name={displayName} />
              ) : (
                <>
                  <button className="bg-teal-600 text-white px-4 py-2 rounded-md font-semibold text-sm hover:bg-teal-700 flex items-center space-x-2 transition">
                    <Plus className="w-4 h-4" />
                    <span>Thêm vào tin</span>
                  </button>

                  <button
                    onClick={() => setEditing(true)}
                    className="bg-gray-200 text-gray-800 px-4 py-2 rounded-md font-semibold text-sm hover:bg-gray-300 flex items-center space-x-2 transition"
                  >
                    <Pencil className="w-4 h-4" />
                    <span>Chỉnh sửa trang cá nhân</span>
                  </button>

                  <button className="bg-gray-200 text-gray-800 px-3 py-2 rounded-md font-semibold text-sm hover:bg-gray-300 transition">
                    <MoreHorizontal className="w-4 h-4" />
                  </button>
                </>
              )}
            </div>
          </div>

          {/* Tabs */}
          <ProfileSubNav active={section} onChange={goTo} />
        </div>

        {/* Content */}
        {section === "friends" ? (
          <div className="bg-slate-100 p-4">
            <ProfileFriendsSection self={p.self} name={displayName} />
          </div>
        ) : (
          <div className="bg-slate-100 p-4 flex flex-col md:flex-row gap-4">
            {/* Left */}
            <div className="w-full md:w-5/12 space-y-4">
              <div className="bg-white p-4 rounded-xl shadow-sm">
                <h2 className="text-lg font-bold mb-3 text-gray-900">
                  Thông tin cá nhân
                </h2>

                <ul className="space-y-3 text-sm text-gray-700">
                  {p.location && (
                    <li className="flex items-center space-x-3">
                      <Home className="w-5 h-5 text-gray-500 shrink-0" />
                      <span>
                        Sống tại{" "}
                        <strong className="text-black">{p.location}</strong>
                      </span>
                    </li>
                  )}

                  {p.website && (
                    <li className="flex items-center space-x-3">
                      <Globe className="w-5 h-5 text-gray-500 shrink-0" />
                      <a
                        href={p.website}
                        target="_blank"
                        rel="noreferrer"
                        className="text-teal-700 hover:underline break-all"
                      >
                        {p.website}
                      </a>
                    </li>
                  )}

                  {p.birthDate && (
                    <li className="flex items-center space-x-3">
                      <Cake className="w-5 h-5 text-gray-500 shrink-0" />
                      <span>
                        Sinh ngày{" "}
                        {new Date(p.birthDate).toLocaleDateString("vi-VN")}
                      </span>
                    </li>
                  )}

                  {!p.location && !p.website && !p.birthDate && (
                    <li className="text-gray-500">Chưa có thông tin.</li>
                  )}
                </ul>

                {p.self && (
                  <button
                    onClick={() => setEditing(true)}
                    className="w-full bg-gray-200 text-gray-800 font-semibold py-1.5 rounded-lg mt-4 hover:bg-gray-300 text-sm transition"
                  >
                    Chỉnh sửa chi tiết
                  </button>
                )}
              </div>

              <div className="bg-white p-4 rounded-xl shadow-sm">
                <h2 className="text-lg font-bold mb-3 text-gray-900">
                  Công việc
                </h2>
                <div className="flex items-center space-x-3 text-sm text-gray-500">
                  <Briefcase className="w-5 h-5 shrink-0" />
                  <span>Chưa có thông tin</span>
                </div>
              </div>

              <div className="bg-white p-4 rounded-xl shadow-sm">
                <h2 className="text-lg font-bold mb-3 text-gray-900">
                  Giáo dục
                </h2>
                <div className="flex items-center space-x-3 text-sm text-gray-500">
                  <GraduationCap className="w-5 h-5 shrink-0" />
                  <span>Chưa có thông tin</span>
                </div>
              </div>
            </div>

            {/* Right */}
            <div className="w-full md:w-7/12 space-y-4">
              {p.self && (
                <div className="bg-white p-4 rounded-xl shadow-sm">
                  <div className="flex space-x-3 pb-3 border-b border-gray-200">
                    <Avatar path={p.avatarUrl} name={displayName} size={40} />
                    <input
                      type="text"
                      placeholder="Bạn đang nghĩ gì?"
                      className="bg-slate-100 rounded-full px-4 py-2 flex-grow focus:outline-none hover:bg-slate-200 cursor-pointer text-sm"
                    />
                  </div>

                  <div className="flex justify-between pt-3">
                    <button className="flex items-center space-x-2 text-gray-600 hover:bg-gray-100 px-2 md:px-4 py-2 rounded-lg font-semibold text-xs md:text-sm flex-1 justify-center transition">
                      <Video className="w-5 h-5 text-red-500" />
                      <span>Video trực tiếp</span>
                    </button>
                    <button className="flex items-center space-x-2 text-gray-600 hover:bg-gray-100 px-2 md:px-4 py-2 rounded-lg font-semibold text-xs md:text-sm flex-1 justify-center transition">
                      <ImageIcon className="w-5 h-5 text-green-500" />
                      <span>Ảnh/video</span>
                    </button>
                    <button className="flex items-center space-x-2 text-gray-600 hover:bg-gray-100 px-2 md:px-4 py-2 rounded-lg font-semibold text-xs md:text-sm flex-1 justify-center transition">
                      <Flag className="w-5 h-5 text-blue-500" />
                      <span>Sự kiện trong đời</span>
                    </button>
                  </div>
                </div>
              )}

              <div className="bg-white p-4 rounded-xl shadow-sm flex items-center justify-between">
                <h3 className="font-bold text-base text-gray-900">
                  Bài viết ({p.postCount})
                </h3>

                <div className="flex space-x-2">
                  <button className="bg-gray-200 text-gray-800 px-3 py-1.5 rounded-lg font-semibold text-xs md:text-sm flex items-center space-x-1.5 hover:bg-gray-300 transition">
                    <Sliders className="w-4 h-4" />
                    <span>Bộ lọc</span>
                  </button>
                  {p.self && (
                    <button className="bg-gray-200 text-gray-800 px-3 py-1.5 rounded-lg font-semibold text-xs md:text-sm flex items-center space-x-1.5 hover:bg-gray-300 transition">
                      <Settings className="w-4 h-4" />
                      <span>Quản lý bài viết</span>
                    </button>
                  )}
                </div>
              </div>

              {postsLoading ? (
                <div>Đang tải bài viết...</div>
              ) : posts.length === 0 ? (
                <div className="text-gray-500">Chưa có bài viết nào.</div>
              ) : (
                <div className="space-y-4">
                  {posts.map((item) => (
                    <PostCard key={item.postId} post={item} />
                  ))}

                  <div ref={loadMoreRef} />

                  {isFetchingNextPage && (
                    <div className="py-4 text-center">
                      Đang tải thêm bài viết...
                    </div>
                  )}
                </div>
              )}
            </div>
          </div>
        )}
      </div>

      {editing && (
        <EditProfileModal data={p} onClose={() => setEditing(false)} />
      )}
    </div>
  );
}
