/**
 * Thu nhỏ + nén ảnh trên trình duyệt trước khi upload.
 * - Cạnh dài tối đa `maxSide` px (mặc định 1920, đủ nét cho bảng tin)
 * - PNG → WebP (giữ nền trong suốt), còn lại → JPEG
 * - GIF giữ nguyên (nén sẽ mất ảnh động)
 * - Kết quả không nhỏ hơn bản gốc, hoặc trình duyệt không hỗ trợ → trả lại file gốc
 */
export async function compressImage(
  file: File,
  { maxSide = 1920, quality = 0.82 }: { maxSide?: number; quality?: number } = {},
): Promise<File> {
  if (!file.type.startsWith("image/") || file.type === "image/gif") return file;

  let bitmap: ImageBitmap;
  try {
    // imageOrientation: xoay đúng chiều ảnh chụp điện thoại (EXIF)
    bitmap = await createImageBitmap(file, { imageOrientation: "from-image" });
  } catch {
    return file;
  }

  const scale = Math.min(1, maxSide / Math.max(bitmap.width, bitmap.height));
  const width = Math.round(bitmap.width * scale);
  const height = Math.round(bitmap.height * scale);

  const canvas = document.createElement("canvas");
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext("2d");
  if (!ctx) {
    bitmap.close();
    return file;
  }
  ctx.drawImage(bitmap, 0, 0, width, height);
  bitmap.close();

  const type = file.type === "image/png" ? "image/webp" : "image/jpeg";
  const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, type, quality));

  // Trình duyệt không xuất được định dạng yêu cầu (VD Safari cũ với WebP) hoặc không nhỏ hơn
  if (!blob || blob.type !== type || blob.size >= file.size) return file;

  const ext = type === "image/webp" ? ".webp" : ".jpg";
  const name = file.name.replace(/\.[^.]+$/, "") + ext;
  return new File([blob], name, { type, lastModified: file.lastModified });
}