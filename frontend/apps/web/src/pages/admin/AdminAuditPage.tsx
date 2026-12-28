import { useState } from "react";

import { admin } from "../../api/client";
import { timeLabel } from "./format";

const ACTIONS: Record<string, string> = {
  REPORT_STATUS_CHANGED: "Đổi trạng thái báo cáo",
  ROLE_GRANTED_BY_CONFIG: "Cấp quyền admin (ADMIN_EMAILS)",
  USER_BANNED: "Khoá tài khoản",
  USER_UNBANNED: "Mở khoá tài khoản",
  USER_ROLE_CHANGED: "Đổi vai trò",
};

export function AdminAuditPage() {
  const [page, setPage] = useState(0);
  const [action, setAction] = useState("");
  const { data, isLoading } = admin.useAuditLogs(page, action);
  const rows = data?.content ?? [];

  return (
    <div className="space-y-4">
      <header className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Nhật ký thao tác</h1>
          <p className="text-sm text-gray-500">Ai đã làm gì, với cái gì, lúc nào. Lưu vĩnh viễn.</p>
        </div>
        <label className="flex items-center gap-2 text-sm text-gray-600">
          Lọc
          <select value={action} onChange={(e) => { setAction(e.target.value); setPage(0); }}
            className="rounded-md border border-gray-200 bg-white px-2 py-1.5 text-sm text-gray-900">
            <option value="">Tất cả</option>
            {Object.entries(ACTIONS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </label>
      </header>

      <section className="overflow-x-auto rounded-xl bg-white shadow-sm">
        {isLoading && <p className="p-4 text-sm text-gray-500">Đang tải...</p>}
        {!isLoading && rows.length === 0 && <p className="p-6 text-center text-sm text-gray-500">Chưa có thao tác nào được ghi lại.</p>}
        {rows.length > 0 && (
          <table className="w-full min-w-[640px] text-left text-sm">
            <thead className="border-b border-gray-200 text-xs text-gray-500">
              <tr>
                <th className="px-4 py-2 font-medium">Thời điểm</th>
                <th className="px-4 py-2 font-medium">Người thực hiện</th>
                <th className="px-4 py-2 font-medium">Hành động</th>
                <th className="px-4 py-2 font-medium">Đối tượng</th>
                <th className="px-4 py-2 font-medium">Chi tiết</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((l) => (
                <tr key={l.id} className="border-b border-gray-100 last:border-0 align-top">
                  <td className="whitespace-nowrap px-4 py-2 tabular-nums text-gray-700">{timeLabel(l.createdAt, true)}</td>
                  <td className="px-4 py-2 text-gray-900">{l.actorName ? (l.actorId ? `@${l.actorName}` : l.actorName) : "—"}</td>
                  <td className="px-4 py-2 text-gray-900">{ACTIONS[l.action] ?? l.action}</td>
                  <td className="px-4 py-2 font-mono text-[12px] text-gray-700">{l.targetType ? `${l.targetType} ${l.targetId?.slice(0, 8) ?? ""}` : "—"}</td>
                  <td className="px-4 py-2 text-gray-700">{l.detail ?? ""}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </section>

      {data && data.totalPages > 1 && (
        <div className="flex items-center justify-end gap-2 text-sm">
          <button type="button" disabled={data.first} onClick={() => setPage((p) => p - 1)} className="rounded-lg bg-white px-3 py-1.5 font-semibold text-gray-800 hover:bg-gray-100 disabled:opacity-40">Trước</button>
          <span className="text-gray-600">Trang {data.number + 1}/{data.totalPages}</span>
          <button type="button" disabled={data.last} onClick={() => setPage((p) => p + 1)} className="rounded-lg bg-white px-3 py-1.5 font-semibold text-gray-800 hover:bg-gray-100 disabled:opacity-40">Sau</button>
        </div>
      )}
    </div>
  );
}

export default AdminAuditPage;
