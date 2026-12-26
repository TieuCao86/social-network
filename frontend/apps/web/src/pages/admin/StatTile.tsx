import type { ReactNode } from "react";

/** Ô số liệu: số lớn + nhãn + dòng phụ */
export function StatTile({ label, value, sub, tone = "default" }: {
  label: string;
  value: ReactNode;
  sub?: ReactNode;
  /** warn: cần chú ý (vd. còn báo cáo chờ xử lý) */
  tone?: "default" | "warn";
}) {
  return (
    <div className="rounded-xl bg-white p-4 shadow-sm">
      <p className="text-sm text-gray-600">{label}</p>
      <p className={`mt-1 text-2xl font-bold tabular-nums ${tone === "warn" ? "text-red-600" : "text-gray-900"}`}>{value}</p>
      {sub && <p className="mt-1 text-xs text-gray-500">{sub}</p>}
    </div>
  );
}
