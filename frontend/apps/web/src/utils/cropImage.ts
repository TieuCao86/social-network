// apps/web/src/utils/cropImage.ts
import type { Area } from "react-easy-crop";

/**
 * Cắt vùng `area` (tính bằng pixel của ảnh gốc) rồi thu về kích thước outW x outH.
 * Trả về Blob JPEG để upload.
 */
export async function getCroppedBlob(
  src: string,
  area: Area,
  outW: number,
  outH: number,
): Promise<Blob> {
  const img = await new Promise<HTMLImageElement>((resolve, reject) => {
    const i = new Image();
    i.onload = () => resolve(i);
    i.onerror = () => reject(new Error("Không đọc được ảnh"));
    i.src = src;
  });

  const canvas = document.createElement("canvas");
  canvas.width = outW;
  canvas.height = outH;

  const ctx = canvas.getContext("2d");
  if (!ctx) throw new Error("Trình duyệt không hỗ trợ canvas");

  ctx.drawImage(img, area.x, area.y, area.width, area.height, 0, 0, outW, outH);

  return new Promise<Blob>((resolve, reject) =>
    canvas.toBlob(
      (blob) => (blob ? resolve(blob) : reject(new Error("Không cắt được ảnh"))),
      "image/jpeg",
      0.9,
    ),
  );
}