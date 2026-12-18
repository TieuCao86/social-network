// api/unwrap.ts – MỚI
import type { ApiResponse } from "../types";

export async function unwrap<T>(p: Promise<ApiResponse<T>>, fallback = "Có lỗi xảy ra"): Promise<T> {
  const res = await p;
  if (!res.success || res.data === undefined) throw new Error(res.message || fallback);
  return res.data;
}

export async function unwrapVoid(p: Promise<ApiResponse<unknown>>, fallback = "Có lỗi xảy ra") {
  const res = await p;
  if (!res.success) throw new Error(res.message || fallback);
}

/** Interceptor reject bằng body ApiResponse, Error thường, hoặc lỗi validation */
export function getErrorMessage(err: unknown): string {
  const e = err as { message?: string; data?: Record<string, string> };
  if (e?.data && typeof e.data === "object") {
    const first = Object.values(e.data)[0];
    if (first) return first;                       // lỗi validation từng field
  }
  return e?.message ?? "Có lỗi xảy ra";
}