// src/components/profile/ImageCropDialog.tsx
import { useEffect, useMemo, useState } from "react";
import Cropper, { type Area } from "react-easy-crop";
import { getCroppedBlob } from "../../utils/cropImage";

type Props = {
  file: File;
  kind: "avatar" | "cover";
  onCancel: () => void;
  onDone: (blob: Blob) => void;
  isSaving?: boolean;
  progress?: number;
};

const PRESET = {
  avatar: { aspect: 1, w: 512, h: 512, shape: "round" as const },
  cover: { aspect: 3, w: 1500, h: 500, shape: "rect" as const },
};

export function ImageCropDialog({ file, kind, onCancel, onDone, isSaving, progress }: Props) {
  const src = useMemo(() => URL.createObjectURL(file), [file]);
  useEffect(() => () => URL.revokeObjectURL(src), [src]);

  const [crop, setCrop] = useState({ x: 0, y: 0 });
  const [zoom, setZoom] = useState(1);
  const [area, setArea] = useState<Area | null>(null);
  const p = PRESET[kind];

  const handleSave = async () => {
    if (!area) return;
    onDone(await getCroppedBlob(src, area, p.w, p.h));
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60">
      <div className="w-full max-w-2xl rounded-xl bg-white p-4">
        <h2 className="mb-3 text-lg font-semibold">
          {kind === "avatar" ? "Cắt ảnh đại diện" : "Cắt ảnh bìa"}
        </h2>

        <div className="relative h-96 bg-gray-900">
          <Cropper
            image={src}
            crop={crop}
            zoom={zoom}
            aspect={p.aspect}
            cropShape={p.shape}
            onCropChange={setCrop}
            onZoomChange={setZoom}
            onCropComplete={(_, px) => setArea(px)}
          />
        </div>

        <input
          type="range" min={1} max={3} step={0.05} value={zoom}
          onChange={(e) => setZoom(Number(e.target.value))}
          className="mt-4 w-full"
        />

        {isSaving && <p className="mt-2 text-sm text-gray-600">Đang tải lên… {progress ?? 0}%</p>}

        <div className="mt-4 flex justify-end gap-2">
          <button onClick={onCancel} disabled={isSaving} className="rounded-md px-4 py-2 hover:bg-gray-100">Hủy</button>
          <button onClick={handleSave} disabled={isSaving || !area} className="rounded-md bg-teal-600 px-4 py-2 text-white disabled:opacity-50">
            Lưu
          </button>
        </div>
      </div>
    </div>
  );
}