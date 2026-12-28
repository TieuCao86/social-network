import { useEffect, useRef, useState } from "react";
import {
  Globe,
  Image as ImageIcon,
  Loader2,
  Lock,
  Users,
  Video,
  X,
} from "lucide-react";
import {
  getErrorMessage,
  toAbsoluteUrl,
  type MediaDraft,
  type PostResponse,
  type PostVisibility,
} from "@social/shared";

import { API_URL, post as postHooks, profile } from "../../api/client";
import { Avatar } from "../ui/Avatar";
import { compressImage } from "../../utils/compressImage";
import { MentionInput } from "../text/MentionInput";

const MAX_FILES = 10;
const MAX_IMAGE_MB = 10;
const MAX_VIDEO_MB = 50;
const ACCEPT =
  "image/jpeg,image/png,image/webp,image/gif,video/mp4,video/webm,video/quicktime";

const VISIBILITY: {
  value: PostVisibility;
  label: string;
  Icon: typeof Globe;
}[] = [
  { value: "PUBLIC", label: "Công khai", Icon: Globe },
  { value: "FRIENDS", label: "Bạn bè", Icon: Users },
  { value: "PRIVATE", label: "Chỉ mình tôi", Icon: Lock },
];

type Draft = MediaDraft & { preview: string; local: boolean };

type Props = {
  /** Truyền bài viết để vào chế độ sửa */
  editing?: PostResponse;
  onDone?: () => void;
};

export function CreatePost({ editing, onDone }: Props) {
  const { data: me } = profile.useMyProfile();
  const create = postHooks.useCreatePost();
  const update = postHooks.useUpdatePost();
  const media = postHooks.useUploadMedia();
  const inputRef = useRef<HTMLInputElement>(null);

  const [content, setContent] = useState(editing?.content ?? "");
  const [visibility, setVisibility] = useState<PostVisibility>(
    editing?.visibility ?? "PUBLIC",
  );
  const [error, setError] = useState<string | null>(null);
  const [preparing, setPreparing] = useState(false); // đang nén ảnh vừa chọn
  const [drafts, setDrafts] = useState<Draft[]>(() =>
    (editing?.mediaList ?? []).map((m) => ({
      key: m.mediaId,
      kind: m.type === "VIDEO" ? "VIDEO" : "IMAGE",
      fileId: m.fileId,
      preview: toAbsoluteUrl(API_URL, m.url) ?? "",
      local: false,
    })),
  );

  // Dọn object URL khi đóng form
  const draftsRef = useRef(drafts);
  draftsRef.current = drafts;
  useEffect(
    () => () =>
      draftsRef.current.forEach(
        (d) => d.local && URL.revokeObjectURL(d.preview),
      ),
    [],
  );

  const busy =
    preparing || media.uploading || create.isPending || update.isPending;
  const canSubmit = (content.trim().length > 0 || drafts.length > 0) && !busy;
  const displayName = me?.fullName || me?.username || "bạn";

  const onPick = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const files = Array.from(e.target.files ?? []);
    e.target.value = "";
    setError(null);

    const room = MAX_FILES - drafts.length;
    if (files.length > room) setError(`Tối đa ${MAX_FILES} ảnh/video mỗi bài.`);

    setPreparing(true);
    const next: Draft[] = [];
    try {
      for (const raw of files.slice(0, room)) {
        const isVideo = raw.type.startsWith("video/");
        // Ảnh: thu nhỏ còn cạnh dài 1920px trước khi kiểm tra dung lượng (ảnh điện thoại 12MB thường còn < 1MB)
        const f = isVideo ? raw : await compressImage(raw);
        const limitMb = isVideo ? MAX_VIDEO_MB : MAX_IMAGE_MB;
        if (f.size > limitMb * 1024 * 1024) {
          setError(`"${raw.name}" vượt quá ${limitMb}MB.`);
          continue;
        }
        next.push({
          key: `${f.name}-${f.lastModified}-${Math.random().toString(36).slice(2)}`,
          kind: isVideo ? "VIDEO" : "IMAGE",
          file: f,
          preview: URL.createObjectURL(f),
          local: true,
        });
      }
    } finally {
      setPreparing(false);
    }
    setDrafts((d) => [...d, ...next]);
  };

  const removeDraft = (key: string) =>
    setDrafts((ds) => {
      const d = ds.find((x) => x.key === key);
      if (d?.local) URL.revokeObjectURL(d.preview);
      return ds.filter((x) => x.key !== key);
    });

  const submit = async () => {
    setError(null);
    try {
      const mediaList = await media.upload(drafts);
      const body = {
        content: content.trim() || undefined,
        visibility,
        mediaList,
      };

      if (editing) {
        await update.mutateAsync({ postId: editing.postId, body });
      } else {
        await create.mutateAsync(body);
        drafts.forEach((d) => d.local && URL.revokeObjectURL(d.preview));
        setContent("");
        setDrafts([]);
        setVisibility("PUBLIC");
      }
      onDone?.();
    } catch (err) {
      if ((err as { name?: string })?.name === "CanceledError") return; // người dùng bấm hủy
      setError(getErrorMessage(err));
    }
  };

  return (
    <div className="bg-white rounded-xl shadow-sm shadow-[0_1px_2px_rgba(0,0,0,0.2)] p-4 space-y-3">
      {/* Người đăng + chế độ hiển thị */}
      <div className="flex items-center gap-3">
        <Avatar
          path={me?.avatarUrl}
          name={me?.fullName || me?.username}
          size={40}
        />
        <div className="flex-1">
          <p className="font-semibold text-sm text-gray-900">{displayName}</p>
          <select
            value={visibility}
            onChange={(e) => setVisibility(e.target.value as PostVisibility)}
            disabled={busy}
            className="mt-0.5 text-xs bg-gray-100 rounded-md px-2 py-0.5 font-medium text-gray-700 focus:outline-none"
          >
            {VISIBILITY.map((v) => (
              <option key={v.value} value={v.value}>
                {v.label}
              </option>
            ))}
          </select>
        </div>
      </div>

      {/* Nội dung */}
      <MentionInput
        multiline
        value={content}
        onValueChange={setContent}
        placeholder={`${displayName.split(" ").pop()} ơi, bạn đang nghĩ gì thế? Gõ @ để gắn thẻ bạn bè`}
        rows={drafts.length ? 2 : 3}
        maxLength={5000}
        disabled={busy}
        wrapperClassName="w-full"
        className="w-full resize-none text-base placeholder-gray-500 focus:outline-none"
      />

      {/* Xem trước ảnh/video */}
      {drafts.length > 0 && (
        <div className="grid grid-cols-3 gap-2">
          {drafts.map((d) => {
            const pct = media.progress[d.key];
            const uploadingThis =
              media.uploading && d.local && (pct ?? 0) < 100;
            return (
              <div
                key={d.key}
                className="relative aspect-square rounded-lg overflow-hidden bg-black"
              >
                {d.kind === "VIDEO" ? (
                  <video
                    src={d.preview}
                    className="w-full h-full object-cover"
                    muted
                    preload="metadata"
                  />
                ) : (
                  <img
                    src={d.preview}
                    alt=""
                    className="w-full h-full object-cover"
                  />
                )}

                {d.kind === "VIDEO" && (
                  <Video className="absolute left-1.5 bottom-1.5 w-4 h-4 text-white drop-shadow" />
                )}

                {uploadingThis && (
                  <div className="absolute inset-0 bg-black/50 flex flex-col items-center justify-center text-white text-xs font-semibold gap-1">
                    <Loader2 className="w-5 h-5 animate-spin" />
                    {pct ?? 0}%
                  </div>
                )}

                {!busy && (
                  <button
                    type="button"
                    onClick={() => removeDraft(d.key)}
                    className="absolute top-1 right-1 w-6 h-6 rounded-full bg-white/90 hover:bg-white flex items-center justify-center"
                    aria-label="Bỏ"
                  >
                    <X className="w-4 h-4" />
                  </button>
                )}
              </div>
            );
          })}
        </div>
      )}

      {error && <p className="text-sm text-red-600">{error}</p>}

      {/* Thanh công cụ */}
      <div className="flex items-center justify-between border-t border-gray-100 pt-3">
        <button
          type="button"
          onClick={() => inputRef.current?.click()}
          disabled={busy || drafts.length >= MAX_FILES}
          className="flex items-center gap-2 px-3 py-2 rounded-lg text-sm font-semibold text-gray-600 hover:bg-gray-100 disabled:opacity-50"
        >
          <ImageIcon className="w-5 h-5 text-green-500" />
          Ảnh/video
          <span className="text-xs font-normal text-gray-400">
            ({drafts.length}/{MAX_FILES})
          </span>
        </button>
        <input
          ref={inputRef}
          type="file"
          accept={ACCEPT}
          multiple
          hidden
          onChange={onPick}
        />

        <div className="flex gap-2">
          {media.uploading && (
            <button
              type="button"
              onClick={media.cancel}
              className="px-3 py-2 rounded-lg text-sm hover:bg-gray-100"
            >
              Hủy tải
            </button>
          )}
          {editing && !busy && (
            <button
              type="button"
              onClick={onDone}
              className="px-3 py-2 rounded-lg text-sm hover:bg-gray-100"
            >
              Hủy
            </button>
          )}
          <button
            type="button"
            onClick={submit}
            disabled={!canSubmit}
            className="px-5 py-2 rounded-lg bg-teal-600 text-white text-sm font-semibold hover:bg-teal-700 disabled:opacity-50"
          >
            {busy ? "Đang xử lý…" : editing ? "Lưu" : "Đăng"}
          </button>
        </div>
      </div>
    </div>
  );
}
