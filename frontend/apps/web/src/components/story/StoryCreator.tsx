import { useEffect, useRef, useState } from "react";
import { ImagePlus, Type, X } from "lucide-react";
import { getErrorMessage, STORY_BACKGROUNDS, storyBackground } from "@social/shared";

import { story } from "../../api/client";
import { compressImage } from "../../utils/compressImage";
import { toast } from "../ui/toast";

const MAX_VIDEO_MB = 50;
const MAX_CAPTION = 250;

type Mode = "pick" | "media" | "text";

export function StoryCreator({ onClose }: { onClose: () => void }) {
  const create = story.useCreateStory();
  const [mode, setMode] = useState<Mode>("pick");
  const [file, setFile] = useState<File | null>(null);
  const [preview, setPreview] = useState<string | null>(null);
  const [caption, setCaption] = useState("");
  const [bg, setBg] = useState("teal");
  const inputRef = useRef<HTMLInputElement>(null);

  const isVideo = !!file?.type.startsWith("video/");

  useEffect(() => () => {
    if (preview) URL.revokeObjectURL(preview);
  }, [preview]);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && !create.isPending && onClose();
    document.addEventListener("keydown", onKey);
    const old = document.body.style.overflow;
    document.body.style.overflow = "hidden";
    return () => {
      document.removeEventListener("keydown", onKey);
      document.body.style.overflow = old;
    };
  }, [onClose, create.isPending]);

  const pickFile = (f?: File) => {
    if (!f) return;
    if (!f.type.startsWith("image/") && !f.type.startsWith("video/")) {
      toast.error("Chỉ hỗ trợ ảnh hoặc video.");
      return;
    }
    if (f.type.startsWith("video/") && f.size > MAX_VIDEO_MB * 1024 * 1024) {
      toast.error(`Video tối đa ${MAX_VIDEO_MB}MB.`);
      return;
    }
    setFile(f);
    setPreview(URL.createObjectURL(f));
    setMode("media");
  };

  const share = async () => {
    try {
      if (mode === "text") {
        if (!caption.trim()) return;
        await create.mutateAsync({ caption, background: bg });
      } else if (file) {
        const upload = isVideo ? file : await compressImage(file, { maxSide: 1600 });
        await create.mutateAsync({ file: upload, mediaType: isVideo ? "VIDEO" : "IMAGE", caption });
      }
      toast.success("Đã đăng tin. Tin tự ẩn sau 24 giờ.");
      onClose();
    } catch (e) {
      toast.error(getErrorMessage(e));
    }
  };

  const canShare = mode === "text" ? !!caption.trim() : !!file;

  return (
    <div className="fixed inset-0 z-[60] flex items-center justify-center bg-black/60 p-4" onClick={() => !create.isPending && onClose()}>
      <div className="w-full max-w-[420px] overflow-hidden rounded-xl bg-white shadow-2xl" onClick={(e) => e.stopPropagation()} role="dialog" aria-modal="true" aria-label="Tạo tin">
        <div className="relative border-b border-gray-200 py-3 text-center">
          <h2 className="text-lg font-bold text-gray-900">Tạo tin</h2>
          <button type="button" onClick={onClose} disabled={create.isPending} aria-label="Đóng"
            className="absolute right-3 top-1/2 flex h-9 w-9 -translate-y-1/2 items-center justify-center rounded-full bg-gray-200 hover:bg-gray-300">
            <X className="h-5 w-5 text-gray-600" />
          </button>
        </div>

        <input ref={inputRef} type="file" accept="image/*,video/*" className="hidden" onChange={(e) => pickFile(e.target.files?.[0])} />

        {mode === "pick" && (
          <div className="grid grid-cols-2 gap-3 p-4">
            <button type="button" onClick={() => inputRef.current?.click()}
              className="flex h-56 flex-col items-center justify-center gap-3 rounded-xl text-white transition hover:opacity-90"
              style={{ background: STORY_BACKGROUNDS.ocean }}>
              <span className="flex h-12 w-12 items-center justify-center rounded-full bg-white/90 text-gray-900"><ImagePlus className="h-6 w-6" /></span>
              <span className="text-sm font-semibold">Tạo tin ảnh / video</span>
            </button>
            <button type="button" onClick={() => setMode("text")}
              className="flex h-56 flex-col items-center justify-center gap-3 rounded-xl text-white transition hover:opacity-90"
              style={{ background: STORY_BACKGROUNDS.sunset }}>
              <span className="flex h-12 w-12 items-center justify-center rounded-full bg-white/90 text-gray-900"><Type className="h-6 w-6" /></span>
              <span className="text-sm font-semibold">Tạo tin dạng chữ</span>
            </button>
          </div>
        )}

        {mode === "media" && preview && (
          <div className="space-y-3 p-4">
            <div className="relative mx-auto aspect-[9/16] max-h-[52vh] overflow-hidden rounded-xl bg-black">
              {isVideo
                ? <video src={preview} controls muted className="h-full w-full object-contain" />
                : <img src={preview} alt="Ảnh xem trước" className="h-full w-full object-contain" />}
            </div>
            <input value={caption} onChange={(e) => setCaption(e.target.value.slice(0, MAX_CAPTION))} placeholder="Thêm chú thích (không bắt buộc)"
              className="w-full rounded-lg bg-gray-100 px-3 py-2 text-sm outline-none focus:ring-2 focus:ring-teal-500" />
            <button type="button" onClick={() => inputRef.current?.click()} className="text-sm font-semibold text-teal-700 hover:underline">Chọn ảnh/video khác</button>
          </div>
        )}

        {mode === "text" && (
          <div className="space-y-3 p-4">
            <div className="flex aspect-[9/16] max-h-[52vh] items-center justify-center rounded-xl p-6" style={{ background: storyBackground(bg) }}>
              <textarea autoFocus value={caption} onChange={(e) => setCaption(e.target.value.slice(0, MAX_CAPTION))} placeholder="Bắt đầu nhập"
                rows={5} aria-label="Nội dung tin"
                className="w-full resize-none bg-transparent text-center text-2xl font-bold text-white outline-none placeholder:text-white/70" />
            </div>
            <div className="flex items-center gap-2" role="radiogroup" aria-label="Màu nền">
              {Object.entries(STORY_BACKGROUNDS).map(([key, css]) => (
                <button key={key} type="button" role="radio" aria-checked={bg === key} aria-label={`Nền ${key}`} onClick={() => setBg(key)}
                  className={`h-8 w-8 rounded-full ring-offset-2 transition ${bg === key ? "ring-2 ring-teal-600" : ""}`} style={{ background: css }} />
              ))}
              <span className="ml-auto text-xs text-gray-500">{caption.length}/{MAX_CAPTION}</span>
            </div>
          </div>
        )}

        {mode !== "pick" && (
          <div className="flex gap-2 border-t border-gray-200 p-3">
            <button type="button" onClick={() => { setMode("pick"); setFile(null); setCaption(""); }} disabled={create.isPending}
              className="flex-1 rounded-lg bg-gray-200 py-2 text-sm font-semibold text-gray-800 hover:bg-gray-300">Bỏ</button>
            <button type="button" onClick={share} disabled={!canShare || create.isPending}
              className="flex-1 rounded-lg bg-teal-600 py-2 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-50">
              {create.isPending ? "Đang đăng..." : "Chia sẻ lên tin"}
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
