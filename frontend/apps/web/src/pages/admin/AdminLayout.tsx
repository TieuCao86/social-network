import { NavLink, Navigate, Outlet, Link } from "react-router-dom";
import { Activity, ArrowLeft, Flag, LayoutDashboard, ScrollText, Users } from "lucide-react";

import { auth } from "../../api/client";

const NAV = [
  { to: "/admin", label: "Tổng quan", icon: LayoutDashboard, end: true },
  { to: "/admin/performance", label: "Hiệu năng", icon: Activity, end: false },
  { to: "/admin/users", label: "Người dùng", icon: Users, end: false },
  { to: "/admin/reports", label: "Báo cáo vi phạm", icon: Flag, end: false },
  { to: "/admin/audit", label: "Nhật ký thao tác", icon: ScrollText, end: false },
];

/** Khung trang quản trị. Chỉ ADMIN vào được (backend cũng chặn /api/admin/**). */
export function AdminLayout() {
  const { data: me, isLoading } = auth.useMe();

  if (isLoading) {
    return <div className="flex min-h-screen items-center justify-center bg-[#f0f2f5] text-sm text-gray-500">Đang tải...</div>;
  }
  if (me?.role !== "ADMIN") {
    return <Navigate to="/home" replace />;
  }

  return (
    <div className="min-h-screen bg-[#f0f2f5] md:flex">
      <aside className="border-b border-gray-200 bg-white md:sticky md:top-0 md:h-screen md:w-60 md:shrink-0 md:border-b-0 md:border-r">
        <div className="flex items-center justify-between px-4 py-4 md:block">
          <div>
            <p className="text-lg font-bold text-gray-900">Quản trị</p>
            <p className="text-xs text-gray-500">ConnectHub</p>
          </div>
          <Link to="/home" className="flex items-center gap-1.5 text-sm font-medium text-teal-700 hover:underline md:mt-3">
            <ArrowLeft className="h-4 w-4" /> Về trang chủ
          </Link>
        </div>
        <nav className="flex gap-1 overflow-x-auto px-2 pb-2 md:flex-col md:overflow-visible" aria-label="Quản trị">
          {NAV.map(({ to, label, icon: Icon, end }) => (
            <NavLink
              key={to}
              to={to}
              end={end}
              className={({ isActive }) =>
                `flex shrink-0 items-center gap-3 rounded-lg px-3 py-2 text-sm font-medium transition ${
                  isActive ? "bg-teal-50 text-teal-700" : "text-gray-700 hover:bg-gray-100"
                }`
              }
            >
              <Icon className="h-4 w-4" />
              {label}
            </NavLink>
          ))}
        </nav>
      </aside>

      <main className="min-w-0 flex-1 p-4 md:p-6">
        <Outlet />
      </main>
    </div>
  );
}

export default AdminLayout;
