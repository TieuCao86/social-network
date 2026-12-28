import { useEffect, useState } from "react";
import { Globe, Link2, Lock, Users, X } from "lucide-react";
import { formatRelativeTime, getErrorMessage, toAbsoluteUrl, type PostResponse, type PostVisibility } from "@social/shared";

import { API_URL, auth, post as postHooks, profile } from "../../api/client";
import { Avatar } from "../ui/Avatar";
import { toast } from "../ui/toast";
import { MentionInput } from "../text/MentionInput";
import { RichText } from "../text/RichText";

const AUDIENCE: { value: PostVisibility; label: string; Icon: typeof Globe }[] = [
  { value: "PUBLIC", label: "Công khai", Icon: Globe },
  { value: "FRIENDS", label: "Bạn bè", Icon: Users },
  { value: "PRIVATE", label: "Chỉ mình tôi", Icon: Lock },
];

/** Chia sẻ bài viết lên trang cá nhân kèm lời bình (chia sẻ lại bài chia sẻ thì chia sẻ bài gốc) */
export function ShareDialog({ post, onClose }: { post: PostResponse; onClose: () => void }) {
  const original = post.sharedPost ?? post;
  const { data: me } = auth.useMe();
  const { data: myProfile } = profile.useMyProfile();
  const create = postHooks.useCreatePost();
  const [content, setContent] = useState("");
  const [visibility, setVisibility] = useState<PostVisibility>("PUBLIC");

  const canShare = !post.sharedPostUnavailable && (original.visibility === "PUBLIC" || original.author.userId === me?.userId);
  const authorName = original.author.fullName || original.author.username;
  const cover = original.mediaList?.[0];
  const coverUrl = cover ? toAbsoluteUrl(API_URL, cover.url) : null;

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && !create.isPending && onClose();
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [onClose, create.isPending]);

  const copyLink = async () => {
    await navigator.clipboard.writeText(`${window.location.origin}/posts/${original.postId}`);
    toast.success("Đã sao chép liên kết");
    onClose();
  };

  const share = () =>
    create.mutate(
      { content: content.trim() || undefined, visibility, sharedPostId: original.postId },
      {
        onSuccess: () => {
          toast.success("Đã chia sẻ lên trang cá nhân");
          onClose();
        },
        onError: (e) => toast.error(getErrorMessage(e)),
      },
    );

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4" onClick={() => !create.isPending && onClose()}>
      <div className="w-full max-w-lg overflow-visible rounded-xl bg-white shadow-2xl" role="dialog" aria-modal="true" aria-label="Chia sẻ bài viết" onClick={(e) => e.stopPropagation()}>
        <div className="relative border-b border-gray-200 py-3 text-center">
          <h2 className="text-lg font-bold text-gray-900">Chia sẻ</h2>
          <button type="button" onClick={onClose} aria-label="Đóng"
            className="absolute right-3 top-1/2 flex h-9 w-9 -translate-y-1/2 items-center justify-center rounded-full bg-gray-200 hover:bg-gray-300">
            <X className="h-5 w-5 text-gray-600" />
          </button>
        </div>

        <div className="space-y-3 p-4">
          {canShare ? (
            <>
              <div className="flex items-center gap-2">
                <Avatar path={myProfile?.avatarUrl} name={me?.fullName || me?.username} size={36} />
                <select value={visibility} onChange={(e) => setVisibility(e.target.value as PostVisibility)}
                  aria-label="Ai xem được bài chia sẻ" className="rounded-md bg-gray-100 px-2 py-1 text-xs font-semibold text-gray-800">
                  {AUDIENCE.map((a) => <option key={a.value} value={a.value}>{a.label}</option>)}
                </select>
              </div>
              <MentionInput multiline rows={3} value={content} onValueChange={setContent} maxLength={5000}
                placeholder="Hãy nói gì đó về nội dung này..." ariaLabel="Lời bình khi chia sẻ" wrapperClassName="w-full"
                className="w-full resize-none text-base text-gray-900 placeholder-gray-500 focus:outline-none" />
            </>
          ) : (
            <p className="rounded-lg bg-gray-100 p-3 text-sm text-gray-700">
              Bài viết này không ở chế độ công khai nên chỉ sao chép được liên kết.
            </p>
          )}

          {/* Bài được chia sẻ */}
          <div className="overflow-hidden rounded-lg border border-gray-200">
            {coverUrl && cover?.type !== "VIDEO" && <img src={coverUrl} alt="" className="max-h-56 w-full object-cover" />}
            <div className="p-3">
              <div className="flex items-center gap-2">
                <Avatar path={original.author.avatarUrl} name={authorName} size={28} />
                <span className="text-sm font-semibold text-gray-900">{authorName}</span>
                <span className="text-xs text-gray-500">{formatRelativeTime(original.createdAt)}</span>
              </div>
              {original.content && (
                <p className="mt-2 line-clamp-3 whitespace-pre-line break-words text-sm text-gray-800">
                  <RichText text={original.content} />
                </p>
              )}
            </div>
          </div>
        </div>

        <div className="flex gap-2 border-t border-gray-200 p-3">
          <button type="button" onClick={copyLink}
            className="flex flex-1 items-center justify-center gap-2 rounded-lg bg-gray-200 py-2 text-sm font-semibold text-gray-800 hover:bg-gray-300">
            <Link2 className="h-4 w-4" /> Sao chép liên kết
          </button>
          {canShare && (
            <button type="button" onClick={share} disabled={create.isPending}
              className="flex-1 rounded-lg bg-teal-600 py-2 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-50">
              {create.isPending ? "Đang chia sẻ..." : "Chia sẻ ngay"}
            </button>
          )}
        </div>
      </div>
    </div>
  );
}
