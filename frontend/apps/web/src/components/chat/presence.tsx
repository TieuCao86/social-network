import { formatRelativeTime, type PresenceResponse } from "@social/shared";

/** "Đang hoạt động" / "Hoạt động 5 phút trước" / null (chưa biết) */
export function presenceLabel(p?: PresenceResponse | null): string | null {
  if (!p) return null;
  if (p.online) return "Đang hoạt động";
  if (p.lastSeenAt) return `Hoạt động ${formatRelativeTime(p.lastSeenAt)}`;
  return null;
}

/** Chấm xanh ở góc ảnh đại diện khi người đó đang hoạt động */
export function PresenceDot({ online, size = 12 }: { online?: boolean; size?: number }) {
  if (!online) return null;
  return (
    <span
      className="absolute bottom-0 right-0 rounded-full bg-green-500 ring-2 ring-white"
      style={{ width: size, height: size }}
      aria-label="Đang hoạt động"
    />
  );
}

export const presenceMap = (list?: PresenceResponse[]) =>
  new Map((list ?? []).map((p) => [p.userId, p] as const));
