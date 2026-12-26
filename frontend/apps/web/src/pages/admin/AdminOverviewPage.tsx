import { useState } from "react";
import { Link } from "react-router-dom";

import { admin } from "../../api/client";
import { LineChart } from "../../components/admin/LineChart";
import { StatTile } from "./StatTile";
import { dayLabel, fmtInt } from "./format";

type Metric = "activeUsers" | "newUsers" | "posts" | "messages";
const METRICS: { key: Metric; label: string }[] = [
  { key: "activeUsers", label: "Người dùng hoạt động" },
  { key: "newUsers", label: "Người dùng mới" },
  { key: "posts", label: "Bài viết mới" },
  { key: "messages", label: "Tin nhắn" },
];

export function AdminOverviewPage() {
  const { data, isLoading, isError, refetch } = admin.useAdminOverview();
  const [metric, setMetric] = useState<Metric>("activeUsers");

  if (isLoading) return <p className="text-sm text-gray-500">Đang tải số liệu...</p>;
  if (isError || !data) {
    return (
      <p className="text-sm text-gray-700">
        Không tải được số liệu.{" "}
        <button type="button" onClick={() => refetch()} className="font-semibold text-teal-700 hover:underline">Thử lại</button>
      </p>
    );
  }

  const c = data.counts;
  const current = METRICS.find((m) => m.key === metric)!;

  return (
    <div className="space-y-6">
      <header>
        <h1 className="text-2xl font-bold text-gray-900">Tổng quan</h1>
        <p className="text-sm text-gray-500">Số liệu tính theo giờ Việt Nam. "Hoạt động" là có gọi API khi đã đăng nhập.</p>
      </header>

      <section aria-label="Người dùng" className="grid grid-cols-2 gap-3 lg:grid-cols-4">
        <StatTile label="Tổng người dùng" value={fmtInt(c.usersTotal)} sub={`+${fmtInt(c.usersNewToday)} hôm nay · +${fmtInt(c.usersNew7d)} trong 7 ngày`} />
        <StatTile label="Hoạt động hôm nay" value={fmtInt(c.dau)} sub={`7 ngày: ${fmtInt(c.wau)} · 30 ngày: ${fmtInt(c.mau)}`} />
        <StatTile label="Bài viết" value={fmtInt(c.postsTotal)} sub={`+${fmtInt(c.postsToday)} hôm nay`} />
        <StatTile label="Tin nhắn" value={fmtInt(c.messagesTotal)} sub={`+${fmtInt(c.messagesToday)} hôm nay`} />
        <StatTile label="Bình luận" value={fmtInt(c.commentsTotal)} sub={`+${fmtInt(c.commentsToday)} hôm nay`} />
        <StatTile label="Tin 24 giờ đang hiện" value={fmtInt(c.storiesActive)} />
        <StatTile label="Tài khoản bị khoá" value={fmtInt(c.usersBanned)} />
        <Link to="/admin/reports" className="block rounded-xl focus-visible:outline-2 focus-visible:outline-teal-600">
          <StatTile label="Báo cáo chờ xử lý" value={fmtInt(c.reportsOpen)} tone={c.reportsOpen > 0 ? "warn" : "default"}
            sub={c.reportsOpen > 0 ? "Bấm để xử lý" : "Không có báo cáo mới"} />
        </Link>
      </section>

      <section aria-label="Biểu đồ 30 ngày" className="space-y-3">
        <div className="flex flex-wrap gap-2" role="tablist" aria-label="Chọn số liệu">
          {METRICS.map((m) => (
            <button key={m.key} type="button" role="tab" aria-selected={metric === m.key} onClick={() => setMetric(m.key)}
              className={`rounded-full px-3 py-1.5 text-sm font-semibold transition ${
                metric === m.key ? "bg-teal-100 text-teal-700" : "bg-white text-gray-700 hover:bg-gray-100"
              }`}>
              {m.label}
            </button>
          ))}
        </div>
        <LineChart
          title={`${current.label} theo ngày (30 ngày)`}
          labels={data.daily.map((d) => dayLabel(d.day))}
          series={[{ label: current.label, slot: "1", values: data.daily.map((d) => d[metric]) }]}
          format={fmtInt}
          height={240}
        />
      </section>
    </div>
  );
}

export default AdminOverviewPage;
