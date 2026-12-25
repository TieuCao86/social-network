import { useCallback, useEffect, useRef, useState } from "react";
import { ChevronLeft, ChevronRight, Eye, MoreHorizontal, Pause, Play, Trash2, Volume2, VolumeX, X } from "lucide-react";
import {
  formatRelativeTime,
  getErrorMessage,
  storyBackground,
  toAbsoluteUrl,
  type StoryGroupResponse,
} from "@social/shared";

import { API_URL, story as storyHooks } from "../../api/client";
import { Avatar } from "../ui/Avatar";
import { toast } from "../ui/toast";

/** Ảnh và tin chữ hiện ngần này ms; video chạy hết độ dài của nó */
const IMAGE_MS = 5000;

function ViewersPanel({ storyId, onClose }: { storyId: string; onClose: () => void }) {
  const { data = [], isLoading } = storyHooks.useStoryViewers(storyId);
  return (
    <div className="absolute inset-x-0 bottom-0 z-20 max-h-[60%] overflow-y-auto rounded-t-2xl bg-white p-4 text-gray-900" onClick={(e) => e.stopPropagation()}>
      <div className="mb-3 flex items-center justify-between">
        <h3 className="font-bold">Người xem ({data.length})</h3>
        <button type="button" onClick={onClose} aria-label="Đóng" className="rounded-full p-1.5 hover:bg-gray-100">
          <X className="h-5 w-5" />
        </button>
      </div>
      {isLoading && <p className="text-sm text-gray-500">Đang tải...</p>}
      {!isLoading && data.length === 0 && <p className="text-sm text-gray-500">Chưa có ai xem tin này.</p>}
      <ul className="space-y-2">
        {data.map((v) => (
          <li key={v.user.userId} className="flex items-center gap-3">
            <Avatar path={v.user.avatarUrl} name={v.user.fullName || v.user.username} size={36} />
            <span className="flex-1 truncate text-sm font-medium">{v.user.fullName || v.user.username}</span>
            <span className="text-xs text-gray-500">{formatRelativeTime(v.viewedAt)}</span>
          </li>
        ))}
      </ul>
    </div>
  );
}

export function StoryViewer({ groups: initialGroups, startGroup, myId, onClose }: {
  groups: StoryGroupResponse[];
  startGroup: number;
  myId?: string;
  onClose: () => void;
}) {
  // Giữ thứ tự lúc mở: danh sách tải lại (đổi thứ tự) không làm nhảy sang người khác
  const [groups] = useState(initialGroups);
  const [gi, setGi] = useState(startGroup);
  // Mở tin của người khác: nhảy tới tin đầu tiên chưa xem
  const firstUnseen = (g: StoryGroupResponse) => Math.max(0, g.stories.findIndex((s) => !s.viewedByMe));
  const [si, setSi] = useState(() => firstUnseen(groups[startGroup]));
  const [progress, setProgress] = useState(0);
  const [paused, setPaused] = useState(false);
  const [muted, setMuted] = useState(true);
  const [menuOpen, setMenuOpen] = useState(false);
  const [showViewers, setShowViewers] = useState(false);
  const videoRef = useRef<HTMLVideoElement>(null);
  const markViewed = storyHooks.useMarkStoryViewed();
  const del = storyHooks.useDeleteStory();

  const group = groups[gi];
  const s = group?.stories[si];
  const isMine = group?.author.userId === myId;
  const holding = paused || menuOpen || showViewers;
  const name = group?.author.fullName || group?.author.username || "Người dùng";

  const next = useCallback(() => {
    if (!group) return;
    if (si < group.stories.length - 1) setSi(si + 1);
    else if (gi < groups.length - 1) {
      setGi(gi + 1);
      setSi(firstUnseen(groups[gi + 1]));
    } else onClose();
  }, [gi, si, group, groups, onClose]);

  const prev = useCallback(() => {
    if (si > 0) setSi(si - 1);
    else if (gi > 0) {
      setGi(gi - 1);
      setSi(groups[gi - 1].stories.length - 1);
    }
  }, [gi, si, groups]);

  // Đổi tin: về 0%, đánh dấu đã xem
  useEffect(() => {
    setProgress(0);
    setMenuOpen(false);
    setShowViewers(false);
    if (s && !isMine && !s.viewedByMe) markViewed.mutate(s.storyId);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [s?.storyId]);

  // Ảnh / tin chữ: tự chạy thanh tiến độ
  useEffect(() => {
    if (!s || s.mediaType === "VIDEO" || holding) return;
    const step = 50;
    const t = setInterval(() => setProgress((p) => Math.min(1, p + step / IMAGE_MS)), step);
    return () => clearInterval(t);
  }, [s, holding]);

  useEffect(() => {
    if (progress >= 1) next();
  }, [progress, next]);

  // Video: dừng/chạy theo trạng thái tạm dừng
  useEffect(() => {
    const v = videoRef.current;
    if (!v) return;
    if (holding) v.pause();
    else void v.play().catch(() => {});
  }, [holding, s?.storyId]);

  // Phím: ← → chuyển tin, Space tạm dừng, Esc đóng; khoá cuộn trang phía sau
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
      else if (e.key === "ArrowRight") next();
      else if (e.key === "ArrowLeft") prev();
      else if (e.key === " ") {
        e.preventDefault();
        setPaused((p) => !p);
      }
    };
    document.addEventListener("keydown", onKey);
    const old = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => {
      document.removeEventListener("keydown", onKey);
      document.body.style.overflow = old;
    };
  }, [next, prev, onClose]);

  if (!group || !s) return null;
  const url = toAbsoluteUrl(API_URL, s.mediaUrl);

  const onDelete = () => {
    setMenuOpen(false);
    if (!confirm("Xoá tin này?")) return;
    del.mutate(s.storyId, {
      onSuccess: () => {
        toast.success("Đã xoá tin");
        onClose();
      },
      onError: (e) => toast.error(getErrorMessage(e)),
    });
  };

  return (
    <div className="fixed inset-0 z-[60] flex items-center justify-center bg-black/95" role="dialog" aria-modal="true" aria-label={`Tin của ${name}`}>
      <button type="button" onClick={onClose} aria-label="Đóng" className="absolute right-4 top-4 z-30 rounded-full bg-white/10 p-2 text-white hover:bg-white/20">
        <X className="h-6 w-6" />
      </button>

      {(gi > 0 || si > 0) && (
        <button type="button" onClick={prev} aria-label="Tin trước" className="absolute left-[calc(50%-260px)] z-30 hidden rounded-full bg-white/90 p-2 text-gray-900 hover:bg-white md:block">
          <ChevronLeft className="h-6 w-6" />
        </button>
      )}
      <button type="button" onClick={next} aria-label="Tin sau" className="absolute right-[calc(50%-260px)] z-30 hidden rounded-full bg-white/90 p-2 text-gray-900 hover:bg-white md:block">
        <ChevronRight className="h-6 w-6" />
      </button>

      <div className="relative h-full max-h-[860px] w-full max-w-[420px] overflow-hidden bg-black md:h-[92vh] md:rounded-xl">
        {/* Nội dung */}
        {s.mediaType === "IMAGE" && url && <img src={url} alt={s.caption ?? ""} className="h-full w-full object-contain" />}
        {s.mediaType === "VIDEO" && url && (
          <video
            key={s.storyId}
            ref={videoRef}
            src={url}
            autoPlay
            playsInline
            muted={muted}
            onTimeUpdate={(e) => {
              const v = e.currentTarget;
              if (v.duration) setProgress(v.currentTime / v.duration);
            }}
            onEnded={next}
            className="h-full w-full object-contain"
          />
        )}
        {!s.mediaType && (
          <div className="flex h-full w-full items-center justify-center p-8 text-center" style={{ background: storyBackground(s.background) }}>
            <p className="whitespace-pre-wrap break-words text-2xl font-bold leading-snug text-white">{s.caption}</p>
          </div>
        )}
        {s.mediaType && s.caption && (
          <p className="absolute inset-x-0 bottom-16 mx-4 rounded-lg bg-black/50 px-3 py-2 text-center text-[15px] text-white">{s.caption}</p>
        )}

        {/* Vùng bấm trái/phải để chuyển tin, giữ chuột để tạm dừng */}
        <div className="absolute inset-0 z-10 flex" onPointerDown={() => setPaused(true)} onPointerUp={() => setPaused(false)} onPointerLeave={() => setPaused(false)}>
          <button type="button" aria-label="Tin trước" className="h-full w-1/3 cursor-default" onClick={prev} />
          <button type="button" aria-label="Tin sau" className="h-full w-2/3 cursor-default" onClick={next} />
        </div>

        {/* Thanh tiến độ + đầu tin */}
        <div className="absolute inset-x-0 top-0 z-20 bg-gradient-to-b from-black/60 to-transparent px-3 pb-6 pt-3">
          <div className="flex gap-1">
            {group.stories.map((x, i) => (
              <div key={x.storyId} className="h-[3px] flex-1 overflow-hidden rounded-full bg-white/35">
                <div className="h-full bg-white" style={{ width: `${i < si ? 100 : i === si ? progress * 100 : 0}%` }} />
              </div>
            ))}
          </div>
          <div className="mt-3 flex items-center gap-2 text-white">
            <Avatar path={group.author.avatarUrl} name={name} size={36} />
            <span className="truncate text-sm font-semibold">{isMine ? "Tin của bạn" : name}</span>
            <span className="shrink-0 text-xs text-white/70">{formatRelativeTime(s.createdAt)}</span>
            <div className="ml-auto flex items-center gap-1">
              <button type="button" onClick={() => setPaused((p) => !p)} aria-label={paused ? "Tiếp tục" : "Tạm dừng"} className="rounded-full p-1.5 hover:bg-white/15">
                {paused ? <Play className="h-5 w-5" /> : <Pause className="h-5 w-5" />}
              </button>
              {s.mediaType === "VIDEO" && (
                <button type="button" onClick={() => setMuted((m) => !m)} aria-label={muted ? "Bật tiếng" : "Tắt tiếng"} className="rounded-full p-1.5 hover:bg-white/15">
                  {muted ? <VolumeX className="h-5 w-5" /> : <Volume2 className="h-5 w-5" />}
                </button>
              )}
              {isMine && (
                <div className="relative">
                  <button type="button" onClick={() => setMenuOpen((o) => !o)} aria-label="Tuỳ chọn" className="rounded-full p-1.5 hover:bg-white/15">
                    <MoreHorizontal className="h-5 w-5" />
                  </button>
                  {menuOpen && (
                    <div className="absolute right-0 top-9 w-40 rounded-lg bg-white p-1 text-sm text-gray-900 shadow-xl">
                      <button type="button" onClick={onDelete} className="flex w-full items-center gap-2 rounded-md px-3 py-2 text-red-600 hover:bg-gray-100">
                        <Trash2 className="h-4 w-4" /> Xoá tin
                      </button>
                    </div>
                  )}
                </div>
              )}
            </div>
          </div>
        </div>

        {/* Tin của mình: số người xem */}
        {isMine && (
          <button type="button" onClick={() => setShowViewers(true)} className="absolute bottom-4 left-4 z-20 flex items-center gap-2 rounded-full bg-black/50 px-3 py-1.5 text-sm font-semibold text-white hover:bg-black/70">
            <Eye className="h-4 w-4" /> {s.viewCount ?? 0} người xem
          </button>
        )}
        {showViewers && <ViewersPanel storyId={s.storyId} onClose={() => setShowViewers(false)} />}
      </div>
    </div>
  );
}
