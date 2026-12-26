import { useMemo, useState } from "react";
import type { EndpointStat, PerfRange } from "@social/shared";

import { admin } from "../../api/client";
import { LineChart } from "../../components/admin/LineChart";
import { StatTile } from "./StatTile";
import { fmtInt, fmtMb, fmtMs, fmtUptime, timeLabel } from "./format";

const RANGES: { value: PerfRange; label: string }[] = [
  { value: "1h", label: "1 giờ" },
  { value: "6h", label: "6 giờ" },
  { value: "24h", label: "24 giờ" },
  { value: "7d", label: "7 ngày" },
  { value: "30d", label: "30 ngày" },
];

type SortKey = "totalMs" | "requests" | "p95Ms" | "errors";
const SORTS: { key: SortKey; label: string }[] = [
  { key: "totalMs", label: "Tổng thời gian" },
  { key: "requests", label: "Số request" },
  { key: "p95Ms", label: "p95" },
  { key: "errors", label: "Lỗi 5xx" },
];

function Meter({ value, max }: { value: number; max: number }) {
  const pct = max > 0 ? Math.min(100, (value / max) * 100) : 0;
  const warn = pct >= 85;
  return (
    <div className="mt-2 h-1.5 overflow-hidden rounded-full bg-gray-100" role="meter" aria-valuenow={value} aria-valuemin={0} aria-valuemax={max}>
      <div className={`h-full rounded-full ${warn ? "bg-red-500" : "bg-teal-600"}`} style={{ width: `${pct}%` }} />
    </div>
  );
}

function EndpointTable({ rows }: { rows: EndpointStat[] }) {
  const [sort, setSort] = useState<SortKey>("totalMs");
  const sorted = useMemo(() => [...rows].sort((a, b) => b[sort] - a[sort]), [rows, sort]);

  return (
    <section className="rounded-xl bg-white p-4 shadow-sm" aria-label="Endpoint">
      <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-sm font-semibold text-gray-900">Endpoint (top 30 theo tổng thời gian xử lý)</h2>
        <label className="flex items-center gap-2 text-xs text-gray-600">
          Sắp xếp
          <select value={sort} onChange={(e) => setSort(e.target.value as SortKey)}
            className="rounded-md border border-gray-200 bg-white px-2 py-1 text-xs text-gray-900">
            {SORTS.map((s) => <option key={s.key} value={s.key}>{s.label}</option>)}
          </select>
        </label>
      </div>
      {rows.length === 0 ? (
        <p className="py-4 text-sm text-gray-500">Chưa có request nào trong khoảng này.</p>
      ) : (
        <div className="overflow-x-auto">
          <table className="w-full min-w-[640px] text-left text-sm">
            <thead className="border-b border-gray-200 text-xs text-gray-500">
              <tr>
                <th className="py-2 pr-3 font-medium">Endpoint</th>
                <th className="px-3 py-2 text-right font-medium">Request</th>
                <th className="px-3 py-2 text-right font-medium">Lỗi 5xx</th>
                <th className="px-3 py-2 text-right font-medium">Trung bình</th>
                <th className="px-3 py-2 text-right font-medium">p95</th>
                <th className="py-2 pl-3 text-right font-medium">Chậm nhất</th>
              </tr>
            </thead>
            <tbody>
              {sorted.map((r) => (
                <tr key={`${r.method} ${r.route}`} className="border-b border-gray-100 last:border-0">
                  <td className="py-2 pr-3">
                    <span className="mr-2 inline-block w-14 rounded bg-gray-100 px-1.5 py-0.5 text-center text-[11px] font-semibold text-gray-700">{r.method}</span>
                    <span className="font-mono text-[13px] text-gray-900">{r.route}</span>
                  </td>
                  <td className="px-3 py-2 text-right tabular-nums text-gray-900">{fmtInt(r.requests)}</td>
                  <td className={`px-3 py-2 text-right tabular-nums ${r.errors > 0 ? "font-semibold text-red-600" : "text-gray-500"}`}>{fmtInt(r.errors)}</td>
                  <td className="px-3 py-2 text-right tabular-nums text-gray-900">{fmtMs(r.avgMs)}</td>
                  <td className="px-3 py-2 text-right tabular-nums text-gray-900">{fmtMs(r.p95Ms)}</td>
                  <td className="py-2 pl-3 text-right tabular-nums text-gray-900">{fmtMs(r.maxMs)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

function RequestLog() {
  const [kind, setKind] = useState<"ALL" | "SLOW" | "ERROR">("ALL");
  const [before, setBefore] = useState<string | undefined>();
  const { data = [], isLoading } = admin.useAdminRequests(kind, before);

  const tabs: { key: typeof kind; label: string }[] = [
    { key: "ALL", label: "Tất cả" },
    { key: "ERROR", label: "Lỗi 5xx" },
    { key: "SLOW", label: "Chậm" },
  ];

  return (
    <section className="rounded-xl bg-white p-4 shadow-sm" aria-label="Request chậm và lỗi">
      <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 className="text-sm font-semibold text-gray-900">Request chậm và lỗi gần đây</h2>
          <p className="text-xs text-gray-500">Lưu 30 ngày. "Chậm" là mất từ 1,5 giây trở lên.</p>
        </div>
        <div className="flex gap-1">
          {tabs.map((t) => (
            <button key={t.key} type="button" onClick={() => { setKind(t.key); setBefore(undefined); }}
              className={`rounded-full px-3 py-1 text-xs font-semibold ${kind === t.key ? "bg-teal-100 text-teal-700" : "text-gray-700 hover:bg-gray-100"}`}>
              {t.label}
            </button>
          ))}
        </div>
      </div>

      {isLoading && <p className="py-4 text-sm text-gray-500">Đang tải...</p>}
      {!isLoading && data.length === 0 && <p className="py-4 text-sm text-gray-500">Không có request chậm hay lỗi nào. Tốt!</p>}

      {data.length > 0 && (
        <div className="overflow-x-auto">
          <table className="w-full min-w-[640px] text-left text-sm">
            <thead className="border-b border-gray-200 text-xs text-gray-500">
              <tr>
                <th className="py-2 pr-3 font-medium">Thời điểm</th>
                <th className="px-3 py-2 font-medium">Loại</th>
                <th className="px-3 py-2 font-medium">Đường dẫn</th>
                <th className="px-3 py-2 text-right font-medium">Mã</th>
                <th className="px-3 py-2 text-right font-medium">Thời gian</th>
                <th className="py-2 pl-3 font-medium">Người dùng</th>
              </tr>
            </thead>
            <tbody>
              {data.map((r, i) => (
                <tr key={`${r.at}-${i}`} className="border-b border-gray-100 last:border-0">
                  <td className="whitespace-nowrap py-2 pr-3 tabular-nums text-gray-700">{timeLabel(r.at, true)}</td>
                  <td className="px-3 py-2">
                    <span className={`rounded px-1.5 py-0.5 text-[11px] font-semibold ${r.kind === "ERROR" ? "bg-red-50 text-red-700" : "bg-yellow-50 text-yellow-800"}`}>
                      {r.kind === "ERROR" ? "Lỗi" : "Chậm"}
                    </span>
                  </td>
                  <td className="px-3 py-2 font-mono text-[13px] text-gray-900" title={r.path}>
                    <span className="text-gray-500">{r.method}</span> {r.path}
                  </td>
                  <td className={`px-3 py-2 text-right tabular-nums ${r.status >= 500 ? "font-semibold text-red-600" : "text-gray-900"}`}>{r.status}</td>
                  <td className="px-3 py-2 text-right tabular-nums text-gray-900">{fmtMs(r.durationMs)}</td>
                  <td className="py-2 pl-3 text-gray-700">{r.username ? `@${r.username}` : "—"}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <div className="mt-3 flex justify-end gap-2">
        {before && (
          <button type="button" onClick={() => setBefore(undefined)} className="rounded-lg px-3 py-1.5 text-sm font-semibold text-gray-700 hover:bg-gray-100">
            Mới nhất
          </button>
        )}
        {data.length >= 50 && (
          <button type="button" onClick={() => setBefore(data[data.length - 1].at)} className="rounded-lg bg-gray-100 px-3 py-1.5 text-sm font-semibold text-gray-800 hover:bg-gray-200">
            Xem cũ hơn
          </button>
        )}
      </div>
    </section>
  );
}

export function AdminPerformancePage() {
  const [range, setRange] = useState<PerfRange>("1h");
  const { data, isLoading, isError, isFetching, refetch } = admin.useAdminPerformance(range);

  const withDate = range === "7d" || range === "30d";
  const labels = data?.points.map((p) => timeLabel(p.minute, withDate)) ?? [];
  const tips = data?.points.map((p) => timeLabel(p.minute, true)) ?? [];
  const perMinute = data ? Math.max(1, data.bucketMinutes) : 1;

  return (
    <div className="space-y-6">
      <header className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-gray-900">Hiệu năng</h1>
          <p className="text-sm text-gray-500">
            Chốt mỗi phút, lưu vào DB mỗi giờ. Tự cập nhật mỗi phút{isFetching ? " · đang tải..." : ""}.
          </p>
        </div>
        <div className="flex gap-1 rounded-full bg-white p-1 shadow-sm" role="tablist" aria-label="Khoảng thời gian">
          {RANGES.map((r) => (
            <button key={r.value} type="button" role="tab" aria-selected={range === r.value} onClick={() => setRange(r.value)}
              className={`rounded-full px-3 py-1.5 text-sm font-semibold transition ${range === r.value ? "bg-teal-600 text-white" : "text-gray-700 hover:bg-gray-100"}`}>
              {r.label}
            </button>
          ))}
        </div>
      </header>

      {isLoading && <p className="text-sm text-gray-500">Đang tải số liệu...</p>}
      {isError && !data && (
        <p className="text-sm text-gray-700">
          Không tải được số liệu.{" "}
          <button type="button" onClick={() => refetch()} className="font-semibold text-teal-700 hover:underline">Thử lại</button>
        </p>
      )}

      {data && (
        <>
          <section aria-label="Máy chủ lúc này" className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            <div className="rounded-xl bg-white p-4 shadow-sm">
              <p className="text-sm text-gray-600">RAM (heap)</p>
              <p className="mt-1 text-2xl font-bold tabular-nums text-gray-900">
                {fmtMb(data.server.now.heapUsedMb)} <span className="text-sm font-medium text-gray-500">/ {fmtMb(data.server.now.heapMaxMb)}</span>
              </p>
              <Meter value={data.server.now.heapUsedMb} max={data.server.now.heapMaxMb} />
              <p className="mt-1 text-xs text-gray-500">Ngoài heap: {fmtMb(data.server.now.nonHeapMb)} · Render free giới hạn 512 MB</p>
            </div>
            <div className="rounded-xl bg-white p-4 shadow-sm">
              <p className="text-sm text-gray-600">Kết nối DB</p>
              <p className="mt-1 text-2xl font-bold tabular-nums text-gray-900">
                {data.server.now.dbActive} <span className="text-sm font-medium text-gray-500">/ {data.server.now.dbMax} đang dùng</span>
              </p>
              <Meter value={data.server.now.dbActive} max={data.server.now.dbMax} />
              <p className={`mt-1 text-xs ${data.server.now.dbPending > 0 ? "font-semibold text-red-600" : "text-gray-500"}`}>
                {data.server.now.dbPending > 0 ? `${data.server.now.dbPending} request đang phải chờ kết nối` : `${data.server.now.dbIdle} kết nối rảnh, không ai phải chờ`}
              </p>
            </div>
            <StatTile label="CPU · Thread" value={`${data.server.now.cpuPercent.toFixed(1)}%`} sub={`${data.server.now.threads} thread · ${data.server.now.wsSessions} kết nối realtime`} />
            <StatTile label="Đã chạy liên tục" value={fmtUptime(data.server.now.uptimeSeconds)}
              sub={`Phiên bản ${data.server.version} · Java ${data.server.javaVersion}`} />
          </section>

          <section aria-label="Tổng trong khoảng" className="grid grid-cols-2 gap-3 lg:grid-cols-4">
            <StatTile label="Request" value={fmtInt(data.totals.requests)} sub={`Phút vừa qua: ${fmtInt(data.server.requestsLastMinute)}`} />
            <StatTile label="Tỉ lệ lỗi 5xx" value={`${data.totals.errorRatePercent}%`} tone={data.totals.errors5xx > 0 ? "warn" : "default"}
              sub={`${fmtInt(data.totals.errors5xx)} lỗi 5xx · ${fmtInt(data.totals.errors4xx)} lỗi 4xx`} />
            <StatTile label="p95 cao nhất" value={fmtMs(data.totals.p95MaxMs)} sub={`Phút vừa qua: ${fmtMs(data.server.p95LastMinute)}`} />
            <StatTile label="RAM cao nhất" value={fmtMb(data.totals.peakHeapMb)}
              sub={data.totals.peakDbPending > 0 ? `Lúc đông nhất ${data.totals.peakDbPending} request chờ DB` : "Chưa lúc nào phải chờ DB"} />
          </section>

          <div className="grid gap-4 xl:grid-cols-2">
            <LineChart
              title={perMinute === 1 ? "Request mỗi phút" : `Request mỗi ${perMinute} phút`}
              labels={labels} tooltipLabels={tips} format={fmtInt}
              series={[{ label: "Request", slot: "1", values: data.points.map((p) => p.requests) }]}
            />
            <LineChart
              title="Thời gian phản hồi"
              labels={labels} tooltipLabels={tips} format={fmtMs}
              series={[
                { label: "p50", slot: "1", values: data.points.map((p) => p.p50Ms) },
                { label: "p95", slot: "2", values: data.points.map((p) => p.p95Ms) },
                { label: "p99", slot: "3", values: data.points.map((p) => p.p99Ms) },
              ]}
            />
            <LineChart
              title="Lỗi"
              labels={labels} tooltipLabels={tips} format={fmtInt}
              series={[
                { label: "4xx (lỗi phía người dùng)", slot: "1", values: data.points.map((p) => p.errors4xx) },
                { label: "5xx (lỗi máy chủ)", slot: "2", values: data.points.map((p) => p.errors5xx) },
              ]}
            />
            <LineChart
              title="RAM đang dùng (heap)"
              labels={labels} tooltipLabels={tips} format={(v) => fmtMb(v)}
              reference={{ value: data.server.now.heapMaxMb, label: `Giới hạn ${fmtMb(data.server.now.heapMaxMb)}` }}
              series={[{ label: "Heap", slot: "1", values: data.points.map((p) => p.heapUsedMb) }]}
            />
            <LineChart
              title="Kết nối DB"
              labels={labels} tooltipLabels={tips} format={fmtInt}
              series={[
                { label: "Đang dùng", slot: "1", values: data.points.map((p) => p.dbActive) },
                { label: "Đang chờ", slot: "2", values: data.points.map((p) => p.dbPending) },
              ]}
            />
            <LineChart
              title="Người dùng hoạt động và kết nối realtime"
              labels={labels} tooltipLabels={tips} format={fmtInt}
              series={[
                { label: "Người dùng hoạt động", slot: "1", values: data.points.map((p) => p.activeUsers) },
                { label: "Kết nối WebSocket", slot: "3", values: data.points.map((p) => p.wsSessions) },
              ]}
            />
          </div>

          <EndpointTable rows={data.endpoints} />
        </>
      )}

      <RequestLog />
    </div>
  );
}

export default AdminPerformancePage;
