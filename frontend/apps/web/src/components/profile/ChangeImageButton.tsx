// src/components/profile/ChangeImageButton.tsx
import { useRef, useState } from "react";
import { Camera } from "lucide-react";
import { getErrorMessage } from "@social/shared";
import { profile } from "../../api/client";
import { ImageCropDialog } from "./ImageCropDialog";
import { toast } from "../ui/toast";

const MAX_MB = 10;
const ACCEPT = "image/jpeg,image/png,image/webp"; // khớp whitelist backend (gif không crop được)

export function ChangeImageButton({
  kind,
  label,
}: {
  kind: "avatar" | "cover";
  label?: string;
}) {
  const inputRef = useRef<HTMLInputElement>(null);
  const [file, setFile] = useState<File | null>(null);
  const { change, isPending, progress } = profile.useChangeProfileImage(kind);

  const onPick = (e: React.ChangeEvent<HTMLInputElement>) => {
    const f = e.target.files?.[0];
    e.target.value = ""; // chọn lại cùng file vẫn kích hoạt onChange
    if (!f) return;
    if (f.size > MAX_MB * 1024 * 1024)
      return toast.error(`Ảnh tối đa ${MAX_MB}MB`);
    setFile(f);
  };

  const onDone = async (blob: Blob) => {
    try {
      await change(blob);
      setFile(null);
    } catch (err) {
      toast.error(getErrorMessage(err));
    }
  };

  return (
    <>
      <button
        onClick={() => inputRef.current?.click()}
        className="flex items-center gap-2 rounded-md bg-white px-3 py-1.5 text-sm font-semibold shadow"
      >
        <Camera className="h-4 w-4" /> {label}
      </button>
      <input
        ref={inputRef}
        type="file"
        accept={ACCEPT}
        hidden
        onChange={onPick}
      />
      {file && (
        <ImageCropDialog
          file={file}
          kind={kind}
          onCancel={() => setFile(null)}
          onDone={onDone}
          isSaving={isPending}
          progress={progress}
        />
      )}
    </>
  );
}
