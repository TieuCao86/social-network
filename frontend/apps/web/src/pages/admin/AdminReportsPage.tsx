import { useState } from "react";
import { Link } from "react-router-dom";
import { getErrorMessage, REPORT_REASONS, type ReportStatus } from "@social/shared";

import { admin } from "../../api/client";
import { toast } from "../../components/ui/toast";
import { timeLabel } from "./format";

const TABS: { key: ReportStatus; label: string }[] = [
  { key: "OPEN", label: "Chờ xử lý" },
  { key: "RESOLVED", label: "Đã xử lý" },
  { key: "DISMISSED", label: "Không vi phạm" },
];

const reasonLabel = (r: string) => REPORT_REASONS.find((x) => x.value === r)?.label ?? r;

export function AdminReportsPage() {
  const [status, setStatus] = useState<ReportStatus>("OPEN");
  const [page, setPage] = useState(0);
  const { data, isLoading } = admin.useAdminReports(status, page);
  const update = admin.useUpdateReport();

  const act = (reportId: string, next: ReportStatus, done: string) =>
    update.mutate({ reportId, status: next }, {
      onSuccess: () => toast.success(done),
      onError: (e) => toast.error(getErrorMessage(e)),
    });

  const rows = data?.content ?? [];

  return (
    <div className="space-y-4">
      <header>
        <h1 className="text-2xl font-bold text-gray-900">Báo cáo vi phạm</h1>
        <p className="text-sm text-gray-500">Mỗi lần đổi trạng thái đều được ghi vào Nhật ký thao tác.</p>
      </header>

      <div className="flex gap-1" role="tablist">
        {TABS.map((t) => (
          <button key={t.key} type="button" role="tab" aria-selected={status === t.key} onClick={() => { setStatus(t.key); setPage(0); }}
            className={`rounded-full px-3 py-1.5 text-sm font-semibold ${status === t.key ? "bg-teal-100 text-teal-700" : "bg-white text-gray-700 hover:bg-gray-100"}`}>
            {t.label}
          </button>
        ))}
      </div>

      <section className="rounded-xl bg-white shadow-sm">
        {isLoading && <p className="p-4 text-sm text-gray-500">Đang tải...</p>}
        {!isLoading && rows.length === 0 && (
          <p className="p-6 text-center text-sm text-gray-500">{status === "OPEN" ? "Không có báo cáo nào chờ xử lý." : "Chưa có báo cáo nào."}</p>
        )}
        <ul className="divide-y divide-gray-100">
          {rows.map((r) => (
            <li key={r.reportId} className="flex flex-wrap items-start justify-between gap-3 p-4">
              <div className="min-w-0 flex-1">
                <p className="text-sm font-semibold text-gray-900">
                  {reasonLabel(r.reason)}
                  <span className="ml-2 rounded bg-gray-100 px-1.5 py-0.5 text-[11px] font-semibold text-gray-700">
                    {r.targetType === "POST" ? "Bài viết" : "Tài khoản"}
                  </span>
                </p>
                {r.details && <p className="mt-1 text-sm text-gray-700">“{r.details}”</p>}
                <p className="mt-1 text-xs text-gray-500">
                  Báo cáo lúc {timeLabel(r.createdAt, true)}
                  {r.handledAt && ` · xử lý lúc ${timeLabel(r.handledAt, true)}`}
                </p>
                <Link
                  to={r.targetType === "POST" ? `/posts/${r.targetId}` : `/profile/${r.targetId}`}
                  target="_blank"
                  className="mt-1 inline-block text-sm font-semibold text-teal-700 hover:underline"
                >
                  Xem {r.targetType === "POST" ? "bài viết" : "tài khoản"} bị báo cáo
                </Link>
              </div>
              <div className="flex shrink-0 gap-2">
                {status === "OPEN" ? (
                  <>
                    <button type="button" disabled={update.isPending} onClick={() => act(r.reportId, "DISMISSED", "Đã đánh dấu không vi phạm")}
                      className="rounded-lg bg-gray-100 px-3 py-1.5 text-sm font-semibold text-gray-800 hover:bg-gray-200 disabled:opacity-50">
                      Không vi phạm
                    </button>
                    <button type="button" disabled={update.isPending} onClick={() => act(r.reportId, "RESOLVED", "Đã đánh dấu đã xử lý")}
                      className="rounded-lg bg-teal-600 px-3 py-1.5 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-50">
                      Đã xử lý
                    </button>
                  </>
                ) : (
                  <button type="button" disabled={update.isPending} onClick={() => act(r.reportId, "OPEN", "Đã mở lại báo cáo")}
                    className="rounded-lg bg-gray-100 px-3 py-1.5 text-sm font-semibold text-gray-800 hover:bg-gray-200 disabled:opacity-50">
                    Mở lại
                  </button>
                )}
              </div>
            </li>
          ))}
        </ul>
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

export default AdminReportsPage;
