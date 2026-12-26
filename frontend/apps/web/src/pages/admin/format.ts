/** Định dạng số liệu trang quản trị */
export const fmtInt = (v: number) => new Intl.NumberFormat("vi-VN").format(Math.round(v));

export const fmtMs = (v: number) => (v >= 1000 ? `${(v / 1000).toFixed(v >= 10000 ? 0 : 1)}s` : `${Math.round(v)}ms`);

export const fmtMb = (v: number) => (v >= 1024 ? `${(v / 1024).toFixed(1)} GB` : `${Math.round(v)} MB`);

export function fmtUptime(sec: number) {
  const d = Math.floor(sec / 86400);
  const h = Math.floor((sec % 86400) / 3600);
  const m = Math.floor((sec % 3600) / 60);
  if (d > 0) return `${d} ngày ${h} giờ`;
  if (h > 0) return `${h} giờ ${m} phút`;
  return `${m} phút`;
}

export const timeLabel = (iso: string, withDate = false) => {
  const d = new Date(iso);
  const hm = d.toLocaleTimeString("vi-VN", { hour: "2-digit", minute: "2-digit" });
  return withDate ? `${d.toLocaleDateString("vi-VN", { day: "2-digit", month: "2-digit" })} ${hm}` : hm;
};

export const dayLabel = (isoDay: string) => {
  const [, m, d] = isoDay.split("-");
  return `${d}/${m}`;
};
