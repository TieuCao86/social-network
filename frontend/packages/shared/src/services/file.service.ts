// services/file.service.ts – MỚI
import type { ApiClient } from "../api/api-client";
import { unwrap } from "../api/unwrap";
import type { FileResponse, UploadInput } from "../types";

export interface UploadOptions {
  onProgress?: (percent: number) => void;
  signal?: AbortSignal;
}

export const createFileService = (client: ApiClient) => ({
  upload: (file: UploadInput, opts: UploadOptions = {}) => {
    const form = new FormData();
    if (typeof Blob !== "undefined" && file instanceof Blob) {
      // Blob sau khi crop không có tên → đặt tên để backend đoán đuôi file
      form.append("file", file, (file as File).name ?? "image.jpg");
    } else {
      form.append("file", file as any);           // React Native: { uri, name, type }
    }

    return unwrap(
      client.post<FileResponse>("/api/files", form, {
        // GHI ĐÈ header JSON mặc định (lỗi #3). Axios tự thêm boundary.
        headers: { "Content-Type": "multipart/form-data" },
        timeout: 60_000,
        signal: opts.signal,
        onUploadProgress: (e) => {
          if (e.total) opts.onProgress?.(Math.round((e.loaded * 100) / e.total));
        },
      }),
      "Tải ảnh thất bại",
    );
  },
});

/** avatarUrl từ backend là đường dẫn tương đối */
export const toAbsoluteUrl = (baseURL: string, path?: string | null) =>
  path ? (path.startsWith("http") ? path : `${baseURL}${path}`) : undefined;