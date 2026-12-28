import { useEffect, useState } from "react";
import { Search, X } from "lucide-react";
import { getErrorMessage, type AdminUserRole, type AdminUserRow } from "@social/shared";

import { admin, auth } from "../../api/client";
import { Avatar } from "../../components/ui/Avatar";
import { toast } from "../../components/ui/toast";
import { dayLabel, fmtInt, timeLabel } from "./format";

const STATUS: Record<string, { label: string; cls: string }> = {
  ACTIVE: { label: "Hoạt động", cls: "bg-teal-50 text-teal-800" },
  INACTIVE: { label: "Ngừng hoạt động", cls: "bg-gray-100 text-gray-700" },
  BANNED: { label: "Đang bị khoá", cls: "bg-red-50 text-red-700" },
};

const ROLES: Record<AdminUserRole, string> = { USER: "Người dùng", MODERATOR: "Kiểm duyệt viên", ADMIN: "Quản trị viên" };

const BAN_OPTIONS: { days: number | null; label: string }[] = [
  { days: 1, label: "1 ngày" },
  { days: 3, label: "3 ngày" },
  { days: 7, label: "7 ngày" },
  { days: 30, label: "30 ngày" },
  { days: null, label: "Vĩnh viễn" },
];

const dateLabel = (iso: string) => new Date(iso).toLocaleDateString("vi-VN");

function banLabel(u: AdminUserRow) {
  if (u.status !== "BANNED") return null;
  return u.bannedUntil ? `đến ${timeLabel(u.bannedUntil, true)}` : "vĩnh viễn";
}

/** Hộp khoá tài khoản: chọn thời hạn + lý do */
function BanDialog({ user, onClose }: { user: AdminUserRow; onClose: () => void }) {
  const [days, setDays] = useState<number | null>(7);
  const [reason, setReason] = useState("");
  const moderate = admin.useModerateUser();

  const submit = () =>
    moderate.mutate(
      { kind: "ban", userId: user.userId, days, reason: reason.trim() },
      {
        onSuccess: () => {
          toast.success(`Đã khoá @${user.username}`);
          onClose();
        },
        onError: (e) => toast.error(getErrorMessage(e)),
      },
    );

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4" onClick={onClose}>
      <div role="dialog" aria-modal="true" aria-label="Khoá tài khoản" onClick={(e) => e.stopPropagation()}
        className="w-full max-w-md rounded-xl bg-white p-5 shadow-2xl">
        <h2 className="text-lg font-bold text-gray-900">Khoá @{user.username}</h2>
        <p className="mt-1 text-sm text-gray-500">Người này bị đăng xuất và không đăng nhập được cho tới khi hết hạn khoá.</p>

        <fieldset className="mt-4">
          <legend className="text-sm font-medium text-gray-800">Thời hạn</legend>
          <div className="mt-2 flex flex-wrap gap-2">
            {BAN_OPTIONS.map((o) => (
              <button key={o.label} type="button" onClick={() => setDays(o.days)} aria-pressed={days === o.days}
                className={`rounded-full px-3 py-1.5 text-sm font-semibold ${days === o.days ? "bg-red-600 text-white" : "bg-gray-100 text-gray-800 hover:bg-gray-200"}`}>
                {o.label}
              </button>
            ))}
          </div>
        </fieldset>

        <label className="mt-4 block">
          <span className="text-sm font-medium text-gray-800">Lý do (người dùng sẽ thấy khi đăng nhập)</span>
          <textarea value={reason} onChange={(e) => setReason(e.target.value.slice(0, 500))} rows={3}
            placeholder="Ví dụ: Đăng nội dung spam nhiều lần"
            className="mt-1 w-full resize-none rounded-md border border-gray-300 bg-white px-3 py-2 text-sm text-gray-900 focus:outline-none focus:ring-2 focus:ring-red-500" />
        </label>

        <div className="mt-4 flex justify-end gap-2">
          <button type="button" onClick={onClose} className="rounded-lg px-4 py-2 text-sm font-semibold text-gray-700 hover:bg-gray-100">Huỷ</button>
          <button type="button" onClick={submit} disabled={moderate.isPending}
            className="rounded-lg bg-red-600 px-4 py-2 text-sm font-semibold text-white hover:bg-red-700 disabled:opacity-50">
            {moderate.isPending ? "Đang khoá..." : "Khoá tài khoản"}
          </button>
        </div>
      </div>
    </div>
  );
}

/** Bảng chi tiết bên phải: số liệu + thao tác */
function UserDetailPanel({ userId, myId, onClose }: { userId: string; myId?: string; onClose: () => void }) {
  const { data, isLoading } = admin.useAdminUser(userId);
  const moderate = admin.useModerateUser();
  const [banning, setBanning] = useState(false);
  const u = data?.user;
  const locked = !u || u.userId === myId || u.role === "ADMIN";

  const unban = () =>
    u && moderate.mutate({ kind: "unban", userId: u.userId }, {
      onSuccess: () => toast.success(`Đã mở khoá @${u.username}`),
      onError: (e) => toast.error(getErrorMessage(e)),
    });

  const changeRole = (role: AdminUserRole) =>
    u && role !== u.role && moderate.mutate({ kind: "role", userId: u.userId, role }, {
      onSuccess: () => toast.success(`Đã đổi vai trò. @${u.username} cần đăng nhập lại để áp dụng.`),
      onError: (e) => toast.error(getErrorMessage(e)),
    });

  const stats = data
    ? [
        ["Bài viết", data.posts],
        ["Bình luận", data.comments],
        ["Tin nhắn đã gửi", data.messagesSent],
        ["Bạn bè", data.friends],
        ["Bị báo cáo", data.reportsAgainst],
        ["Báo cáo chưa xử lý", data.reportsOpenAgainst],
      ] as const
    : [];

  return (
    <aside className="rounded-xl bg-white p-5 shadow-sm lg:sticky lg:top-20">
      <div className="flex items-start justify-between gap-2">
        <h2 className="font-semibold text-gray-900">Chi tiết</h2>
        <button type="button" onClick={onClose} aria-label="Đóng chi tiết" className="rounded-full p-1 text-gray-500 hover:bg-gray-100">
          <X className="h-4 w-4" />
        </button>
      </div>
      {isLoading && <p className="mt-3 text-sm text-gray-500">Đang tải...</p>}
      {u && data && (
        <div className="mt-3 space-y-4">
          <div className="flex items-center gap-3">
            <Avatar path={u.avatarUrl} name={u.fullName || u.username} size={48} />
            <div className="min-w-0">
              <p className="truncate font-semibold text-gray-900">{u.fullName || u.username}</p>
              <p className="truncate text-sm text-gray-500">@{u.username}</p>
            </div>
          </div>

          <dl className="space-y-1 text-sm">
            <div className="flex justify-between gap-3"><dt className="text-gray-500">Email</dt><dd className="truncate text-gray-900">{u.email ?? "—"}{u.email && !u.emailVerified ? " (chưa xác minh)" : ""}</dd></div>
            <div className="flex justify-between gap-3"><dt className="text-gray-500">Số điện thoại</dt><dd className="text-gray-900">{u.phone ?? "—"}</dd></div>
            <div className="flex justify-between gap-3"><dt className="text-gray-500">Tham gia</dt><dd className="text-gray-900">{dateLabel(u.createdAt)}</dd></div>
            <div className="flex justify-between gap-3"><dt className="text-gray-500">Hoạt động gần nhất</dt><dd className="text-gray-900">{data.lastActiveDay ? dayLabel(data.lastActiveDay) : "—"}</dd></div>
          </dl>

          <div className="grid grid-cols-2 gap-2">
            {stats.map(([label, v]) => (
              <div key={label} className="rounded-lg bg-gray-50 px-3 py-2">
                <p className="text-xs text-gray-500">{label}</p>
                <p className="text-lg font-semibold tabular-nums text-gray-900">{fmtInt(v)}</p>
              </div>
            ))}
          </div>

          {u.status === "BANNED" && (
            <div className="rounded-lg bg-red-50 p-3 text-sm text-red-800">
              <p className="font-semibold">Đang bị khoá {banLabel(u)}</p>
              {u.banReason && <p className="mt-0.5">Lý do: {u.banReason}</p>}
            </div>
          )}

          {locked ? (
            <p className="text-sm text-gray-500">
              {u.userId === myId ? "Đây là tài khoản của bạn." : "Không thao tác được với quản trị viên khác."}
            </p>
          ) : (
            <div className="space-y-3 border-t border-gray-100 pt-3">
              <label className="block">
                <span className="text-sm font-medium text-gray-800">Vai trò</span>
                <select value={u.role} onChange={(e) => changeRole(e.target.value as AdminUserRole)} disabled={moderate.isPending}
                  className="mt-1 w-full rounded-md border border-gray-300 bg-white px-3 py-2 text-sm text-gray-900">
                  {(Object.keys(ROLES) as AdminUserRole[]).map((r) => <option key={r} value={r}>{ROLES[r]}</option>)}
                </select>
              </label>
              {u.status === "BANNED" ? (
                <button type="button" onClick={unban} disabled={moderate.isPending}
                  className="w-full rounded-lg bg-teal-600 py-2 text-sm font-semibold text-white hover:bg-teal-700 disabled:opacity-50">
                  Mở khoá tài khoản
                </button>
              ) : (
                <button type="button" onClick={() => setBanning(true)}
                  className="w-full rounded-lg bg-red-50 py-2 text-sm font-semibold text-red-700 hover:bg-red-100">
                  Khoá tài khoản...
                </button>
              )}
            </div>
          )}
        </div>
      )}
      {banning && u && <BanDialog user={u} onClose={() => setBanning(false)} />}
    </aside>
  );
}

export function AdminUsersPage() {
  const [input, setInput] = useState("");
  const [q, setQ] = useState("");
  const [status, setStatus] = useState("");
  const [role, setRole] = useState("");
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState<string | null>(null);
  const { data: me } = auth.useMe();
  const { data, isLoading, isError } = admin.useAdminUsers(q, status, role, page);
  const rows = data?.content ?? [];

  // Gõ xong 300ms mới tìm
  useEffect(() => {
    const t = setTimeout(() => {
      setQ(input.trim());
      setPage(0);
    }, 300);
    return () => clearTimeout(t);
  }, [input]);

  return (
    <div className="space-y-4">
      <header>
        <h1 className="text-2xl font-bold text-gray-900">Người dùng</h1>
        <p className="text-sm text-gray-500">Tìm tài khoản, khoá hoặc mở khoá, đổi vai trò. Mọi thao tác đều được ghi vào nhật ký.</p>
      </header>

      <div className="flex flex-wrap items-center gap-2">
        <label className="relative min-w-[220px] flex-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-gray-400" />
          <input value={input} onChange={(e) => setInput(e.target.value)} placeholder="Tìm theo tên, @username, email, số điện thoại"
            aria-label="Tìm người dùng"
            className="w-full rounded-lg border border-gray-300 bg-white py-2 pl-9 pr-3 text-sm text-gray-900 focus:outline-none focus:ring-2 focus:ring-teal-500" />
        </label>
        <select value={status} onChange={(e) => { setStatus(e.target.value); setPage(0); }} aria-label="Lọc theo trạng thái"
          className="rounded-lg border border-gray-300 bg-white px-3 py-2 text-sm text-gray-900">
          <option value="">Mọi trạng thái</option>
          {Object.entries(STATUS).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
        </select>
        <select value={role} onChange={(e) => { setRole(e.target.value); setPage(0); }} aria-label="Lọc theo vai trò"
          className="rounded-lg border border-gray-300 bg-white px-3 py-2 text-sm text-gray-900">
          <option value="">Mọi vai trò</option>
          {(Object.keys(ROLES) as AdminUserRole[]).map((r) => <option key={r} value={r}>{ROLES[r]}</option>)}
        </select>
      </div>

      <div className={`grid gap-4 ${selected ? "lg:grid-cols-[1fr_320px]" : ""}`}>
        <section className="overflow-x-auto rounded-xl bg-white shadow-sm">
          {isLoading && <p className="p-4 text-sm text-gray-500">Đang tải...</p>}
          {isError && <p className="p-4 text-sm text-red-600">Không tải được danh sách người dùng.</p>}
          {!isLoading && !isError && rows.length === 0 && <p className="p-6 text-center text-sm text-gray-500">Không có tài khoản nào khớp.</p>}
          {rows.length > 0 && (
            <table className="w-full min-w-[640px] text-left text-sm">
              <thead className="border-b border-gray-200 text-xs text-gray-500">
                <tr>
                  <th className="px-4 py-2 font-medium">Tài khoản</th>
                  <th className="px-4 py-2 font-medium">Liên hệ</th>
                  <th className="px-4 py-2 font-medium">Vai trò</th>
                  <th className="px-4 py-2 font-medium">Trạng thái</th>
                  <th className="px-4 py-2 font-medium">Tham gia</th>
                </tr>
              </thead>
              <tbody>
                {rows.map((u) => (
                  <tr key={u.userId} onClick={() => setSelected(u.userId)}
                    className={`cursor-pointer border-b border-gray-100 last:border-0 ${selected === u.userId ? "bg-teal-50" : "hover:bg-gray-50"}`}>
                    <td className="px-4 py-2">
                      <button type="button" className="flex items-center gap-2 text-left" onClick={() => setSelected(u.userId)}>
                        <Avatar path={u.avatarUrl} name={u.fullName || u.username} size={32} />
                        <span className="min-w-0">
                          <span className="block truncate font-medium text-gray-900">{u.fullName || u.username}</span>
                          <span className="block truncate text-xs text-gray-500">@{u.username}</span>
                        </span>
                      </button>
                    </td>
                    <td className="px-4 py-2 text-gray-700">{u.email ?? u.phone ?? "—"}</td>
                    <td className="whitespace-nowrap px-4 py-2 text-gray-900">{ROLES[u.role] ?? u.role}</td>
                    <td className="px-4 py-2">
                      <span className={`whitespace-nowrap rounded-full px-2 py-0.5 text-xs font-semibold ${STATUS[u.status]?.cls ?? ""}`}>
                        {STATUS[u.status]?.label ?? u.status}{u.status === "BANNED" ? ` ${banLabel(u)}` : ""}
                      </span>
                    </td>
                    <td className="whitespace-nowrap px-4 py-2 tabular-nums text-gray-700">{dateLabel(u.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </section>

        {selected && <UserDetailPanel userId={selected} myId={me?.userId} onClose={() => setSelected(null)} />}
      </div>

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

export default AdminUsersPage;
