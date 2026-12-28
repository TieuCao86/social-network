import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import {
  Globe,
  Link2,
  Lock,
  MessageSquare,
  MoreHorizontal,
  Pencil,
  Share2,
  ThumbsUp,
  Trash2,
  Users,
  Flag,
} from "lucide-react";
import {
  formatRelativeTime,
  getErrorMessage,
  ReactionType,
  toAbsoluteUrl,
  type MediaItemResponse,
  type PostResponse,
  type PostVisibility,
} from "@social/shared";

import { API_URL, auth, post as postHooks } from "../../api/client";
import { CommentSection } from "../comment/CommentSection";
import { CreatePost } from "./CreatePost";
import { Avatar } from "../ui/Avatar";
import { toast } from "../ui/toast";
import { ReportDialog } from "../report/ReportDialog";
import { RichText } from "../text/RichText";
import { ShareDialog } from "./ShareDialog";

const REACTIONS = [
  {
    type: ReactionType.LIKE,
    emoji: "👍",
    label: "Thích",
    color: "text-teal-600",
  },
  {
    type: ReactionType.LOVE,
    emoji: "❤️",
    label: "Yêu thích",
    color: "text-red-500",
  },
  {
    type: ReactionType.HAHA,
    emoji: "😂",
    label: "Haha",
    color: "text-yellow-500",
  },
  {
    type: ReactionType.WOW,
    emoji: "😮",
    label: "Wow",
    color: "text-yellow-600",
  },
  {
    type: ReactionType.SAD,
    emoji: "😢",
    label: "Buồn",
    color: "text-yellow-500",
  },
  {
    type: ReactionType.ANGRY,
    emoji: "😡",
    label: "Phẫn nộ",
    color: "text-orange-600",
  },
];

const VISIBILITY: Record<
  PostVisibility,
  { Icon: typeof Globe; label: string }
> = {
  PUBLIC: { Icon: Globe, label: "Công khai" },
  FRIENDS: { Icon: Users, label: "Bạn bè" },
  PRIVATE: { Icon: Lock, label: "Chỉ mình tôi" },
};

function MediaGrid({
  media,
  postId,
}: {
  media: MediaItemResponse[];
  postId: string;
}) {
  if (!media.length) return null;

  const sorted = [...media].sort((a, b) => a.sortOrder - b.sortOrder);
  const shown = sorted.slice(0, 4);
  const extra = sorted.length - shown.length;
  const single = sorted.length === 1;

  return (
    <div
      className={`grid gap-0.5 bg-gray-100 ${single ? "grid-cols-1" : "grid-cols-2"}`}
    >
      {shown.map((m, i) => {
        const src = toAbsoluteUrl(API_URL, m.url) ?? "";
        const tall = sorted.length === 3 && i === 0; // 3 ảnh: ảnh đầu cao gấp đôi
        return (
          <div
            key={m.mediaId}
            className={`relative bg-black overflow-hidden ${single ? "" : "aspect-square"} ${tall ? "row-span-2 !aspect-auto" : ""}`}
          >
            {m.type === "VIDEO" ? (
              <video
                src={src}
                controls
                preload="metadata"
                className={`w-full h-full ${single ? "max-h-[600px] object-contain" : "object-cover"}`}
              />
            ) : (
              <img
                src={src}
                alt=""
                loading="lazy"
                className={`w-full h-full ${single ? "max-h-[600px] object-contain" : "object-cover"}`}
              />
            )}

            {i === 3 && extra > 0 && (
              <Link
                to={`/posts/${postId}`}
                className="absolute inset-0 bg-black/50 flex items-center justify-center text-white text-3xl font-bold"
              >
                +{extra}
              </Link>
            )}
          </div>
        );
      })}
    </div>
  );
}

type Props = {
  post: PostResponse;
  /** Trang chi tiết: mở sẵn bình luận */
  defaultShowComments?: boolean;
};

/** Bài gốc hiển thị lồng bên trong bài chia sẻ */
function SharedPostEmbed({ post }: { post: PostResponse }) {
  const name = post.author.fullName || post.author.username;
  return (
    <div className="mx-4 mb-3 overflow-hidden rounded-lg border border-gray-200">
      <MediaGrid media={post.mediaList ?? []} postId={post.postId} />
      <div className="p-3">
        <div className="flex items-center gap-2">
          <Link to={`/profile/${post.author.userId}`}>
            <Avatar path={post.author.avatarUrl} name={name} size={32} />
          </Link>
          <div className="min-w-0">
            <Link to={`/profile/${post.author.userId}`} className="block truncate text-sm font-bold text-gray-900 hover:underline">{name}</Link>
            <Link to={`/posts/${post.postId}`} className="text-xs text-gray-500 hover:underline">{formatRelativeTime(post.createdAt)}</Link>
          </div>
        </div>
        {post.content && (
          <p className="mt-2 line-clamp-6 whitespace-pre-line break-words text-sm text-gray-800">
            <RichText text={post.content} />
          </p>
        )}
      </div>
    </div>
  );
}

export function PostCard({ post, defaultShowComments = false }: Props) {
  const { data: me } = auth.useMe();
  const react = postHooks.useReactToPost();
  const remove = postHooks.useDeletePost();

  const [showComments, setShowComments] = useState(defaultShowComments);
  const [showPicker, setShowPicker] = useState(false);
  const [menuOpen, setMenuOpen] = useState(false);
  const [editing, setEditing] = useState(false);
  const [reporting, setReporting] = useState(false);
  const [expanded, setExpanded] = useState(false);
  const [sharing, setSharing] = useState(false);

  const pickerTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const menuRef = useRef<HTMLDivElement>(null);

  // Đóng menu khi bấm ra ngoài
  useEffect(() => {
    if (!menuOpen) return;
    const onDown = (e: MouseEvent) => {
      if (menuRef.current && !menuRef.current.contains(e.target as Node))
        setMenuOpen(false);
    };
    document.addEventListener("mousedown", onDown);
    return () => document.removeEventListener("mousedown", onDown);
  }, [menuOpen]);

  useEffect(
    () => () => {
      if (pickerTimer.current) clearTimeout(pickerTimer.current);
    },
    [],
  );

  const author = post.author;
  const authorName = author.fullName || author.username;
  const isMine = me?.userId === author.userId;
  const vis = VISIBILITY[post.visibility] ?? VISIBILITY.PUBLIC;

  // Dữ liệu đọc thẳng từ cache, hook đã cập nhật lạc quan
  const active = REACTIONS.find((r) => r.type === post.currentUserReaction);
  const top = (post.topReactions ?? [])
    .map((t) => REACTIONS.find((r) => r.type === t))
    .filter((r): r is (typeof REACTIONS)[number] => !!r);

  const reactWith = (type: ReactionType) => {
    setShowPicker(false);
    react.mutate({ postId: post.postId, payload: { type } });
  };

  const openPicker = () => {
    if (pickerTimer.current) clearTimeout(pickerTimer.current);
    setShowPicker(true);
  };
  const closePicker = () => {
    pickerTimer.current = setTimeout(() => setShowPicker(false), 250);
  };

  const handleDelete = () => {
    setMenuOpen(false);
    if (!window.confirm("Xóa bài viết này? Không thể hoàn tác.")) return;
    remove.mutate(post.postId, {
      onError: (e) => toast.error(getErrorMessage(e)),
    });
  };

  const copyLink = async () => {
    setMenuOpen(false);
    await navigator.clipboard.writeText(
      `${window.location.origin}/posts/${post.postId}`,
    );
    toast.success("Đã sao chép liên kết");
  };

  const longText = (post.content?.length ?? 0) > 400 && !expanded;

  return (
    <article className="bg-white rounded-xl shadow-sm shadow-[0_1px_2px_rgba(0,0,0,0.2)] overflow-hidden">
      {/* HEADER */}
      <div className="p-4 flex items-start justify-between">
        <div className="flex items-center gap-3">
          <Link to={`/profile/${author.userId}`}>
            <Avatar path={author.avatarUrl} name={authorName} size={40} />
          </Link>
          <div>
            <Link
              to={`/profile/${author.userId}`}
              className="font-bold text-sm text-gray-900 hover:underline"
            >
              {authorName}
            </Link>
            <div className="flex items-center gap-1 text-xs text-gray-500">
              <Link to={`/posts/${post.postId}`} className="hover:underline">
                {formatRelativeTime(post.createdAt)}
              </Link>
              {post.updatedAt !== post.createdAt && <span>· Đã chỉnh sửa</span>}
              <span>·</span>
              <vis.Icon className="w-3 h-3" aria-label={vis.label} />
            </div>
          </div>
        </div>

        <div className="relative" ref={menuRef}>
          <button
            type="button"
            onClick={() => setMenuOpen((o) => !o)}
            className="text-gray-500 hover:bg-gray-100 p-2 rounded-full"
            aria-label="Tùy chọn"
          >
            <MoreHorizontal className="w-5 h-5" />
          </button>

          {menuOpen && (
            <div className="absolute right-0 top-10 w-52 bg-white rounded-xl shadow-xl border border-gray-100 p-1.5 z-20 text-sm">
              {isMine && (
                <>
                  <button
                    onClick={() => {
                      setMenuOpen(false);
                      setEditing(true);
                    }}
                    className="w-full flex items-center gap-3 px-3 py-2 rounded-lg hover:bg-gray-100"
                  >
                    <Pencil className="w-4 h-4" /> Chỉnh sửa bài viết
                  </button>
                  <button
                    onClick={handleDelete}
                    className="w-full flex items-center gap-3 px-3 py-2 rounded-lg hover:bg-gray-100 text-red-600"
                  >
                    <Trash2 className="w-4 h-4" /> Xóa bài viết
                  </button>
                </>
              )}
              <button
                onClick={copyLink}
                className="w-full flex items-center gap-3 px-3 py-2 rounded-lg hover:bg-gray-100"
              >
                <Link2 className="w-4 h-4" /> Sao chép liên kết
              </button>
              {!isMine && (
                <button
                  onClick={() => {
                    setMenuOpen(false);
                    setReporting(true);
                  }}
                  className="w-full flex items-center gap-3 px-3 py-2 rounded-lg hover:bg-gray-100"
                >
                  <Flag className="w-4 h-4" /> Báo cáo bài viết
                </button>
              )}
            </div>
          )}
        </div>
      </div>

      {/* CONTENT */}
      {post.content && (
        <div className="px-4 pb-3 text-sm text-gray-800 whitespace-pre-line break-words">
          <RichText text={longText ? `${post.content.slice(0, 400)}… ` : post.content} />
          {longText && (
            <button
              onClick={() => setExpanded(true)}
              className="font-semibold text-gray-600 hover:underline"
            >
              Xem thêm
            </button>
          )}
        </div>
      )}

      {/* MEDIA */}
      <MediaGrid media={post.mediaList ?? []} postId={post.postId} />

      {/* BÀI ĐƯỢC CHIA SẺ */}
      {post.sharedPost && <SharedPostEmbed post={post.sharedPost} />}
      {!post.sharedPost && post.sharedPostUnavailable && (
        <div className="mx-4 mb-3 rounded-lg border border-gray-200 bg-gray-50 p-4 text-sm text-gray-600">
          <p className="font-semibold text-gray-800">Nội dung này hiện không hiển thị</p>
          <p>Bài viết gốc đã bị xoá hoặc người đăng đã đổi quyền xem.</p>
        </div>
      )}

      {/* STATS */}
      {(post.totalReactions > 0 || post.commentCount > 0 || post.shareCount > 0) && (
        <div className="px-4 py-2 flex items-center justify-between text-xs text-gray-500">
          <div className="flex items-center gap-1">
            {(top.length ? top : active ? [active] : []).map((r) => (
              <span key={r.type}>{r.emoji}</span>
            ))}
            {post.totalReactions > 0 && <span>{post.totalReactions}</span>}
          </div>
          <div className="flex items-center gap-3">
            {post.commentCount > 0 && (
              <button
                onClick={() => setShowComments(true)}
                className="hover:underline"
              >
                {post.commentCount} bình luận
              </button>
            )}
            {post.shareCount > 0 && <span>{post.shareCount} lượt chia sẻ</span>}
          </div>
        </div>
      )}

      {/* ACTIONS */}
      <div className="mx-3 py-1 border-t border-gray-200 grid grid-cols-3 text-sm font-semibold text-gray-600 relative">
        <div
          className="relative"
          onMouseEnter={openPicker}
          onMouseLeave={closePicker}
        >
          {showPicker && (
            <div className="absolute bottom-full left-0 mb-2 bg-white shadow-xl rounded-full px-2 py-1.5 flex gap-1 border border-gray-200 z-20">
              {REACTIONS.map((r) => (
                <button
                  key={r.type}
                  type="button"
                  title={r.label}
                  onClick={() => reactWith(r.type)}
                  className={`text-2xl hover:scale-125 transition ${post.currentUserReaction === r.type ? "scale-125" : ""}`}
                >
                  {r.emoji}
                </button>
              ))}
            </div>
          )}

          <button
            type="button"
            onClick={() =>
              reactWith(post.currentUserReaction ?? ReactionType.LIKE)
            }
            className={`w-full flex items-center justify-center gap-2 py-2 rounded-lg hover:bg-gray-100 ${active?.color ?? ""}`}
          >
            {active && active.type !== ReactionType.LIKE ? (
              <span>{active.emoji}</span>
            ) : (
              <ThumbsUp className="w-4 h-4" />
            )}
            {active?.label ?? "Thích"}
          </button>
        </div>

        <button
          type="button"
          onClick={() => setShowComments((s) => !s)}
          className="flex items-center justify-center gap-2 py-2 rounded-lg hover:bg-gray-100"
        >
          <MessageSquare className="w-4 h-4" /> Bình luận
        </button>

        <button
          type="button"
          onClick={() => setSharing(true)}
          className="flex items-center justify-center gap-2 py-2 rounded-lg hover:bg-gray-100"
        >
          <Share2 className="w-4 h-4" /> Chia sẻ
        </button>
      </div>

      {sharing && <ShareDialog post={post} onClose={() => setSharing(false)} />}

      {/* COMMENTS */}
      {showComments && (
        <CommentSection postId={post.postId} commentCount={post.commentCount} />
      )}

      {/* EDIT MODAL */}
      {editing && (
        <div
          className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4"
          onClick={() => setEditing(false)}
        >
          <div className="w-full max-w-xl" onClick={(e) => e.stopPropagation()}>
            <CreatePost editing={post} onDone={() => setEditing(false)} />
          </div>
        </div>
      )}
      {reporting && (
        <ReportDialog
          targetType="POST"
          targetId={post.postId}
          targetName={authorName}
          onClose={() => setReporting(false)}
        />
      )}
    </article>
  );
}
