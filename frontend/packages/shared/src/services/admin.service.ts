import type { ApiClient } from "../api/api-client";
import { unwrap } from "../api/unwrap";
import type { PageResponse } from "../types/api";
import type {
  AdminOverview,
  AdminPerformance,
  AdminReport,
  AdminUserDetail,
  AdminUserRole,
  AdminUserRow,
  AuditLogEntry,
  PerfRange,
  ReportStatus,
  RequestSample,
} from "../types/admin";

export const createAdminService = (client: ApiClient) => ({
  overview: () => unwrap(client.get<AdminOverview>("/api/admin/overview"), "Không tải được số liệu"),

  performance: (range: PerfRange) =>
    unwrap(client.get<AdminPerformance>("/api/admin/performance", { params: { range } }), "Không tải được hiệu năng"),

  requests: (kind: "ALL" | "SLOW" | "ERROR", before?: string) =>
    unwrap(
      client.get<RequestSample[]>("/api/admin/performance/requests", { params: { kind, before, limit: 50 } }),
      "Không tải được danh sách request",
    ),

  auditLogs: (page: number, action?: string) =>
    unwrap(
      client.get<PageResponse<AuditLogEntry>>("/api/admin/audit-logs", { params: { page, size: 30, action: action || undefined } }),
      "Không tải được nhật ký",
    ),

  reports: (status: ReportStatus, page: number) =>
    unwrap(
      client.get<PageResponse<AdminReport>>("/api/admin/reports", { params: { status, page, size: 20 } }),
      "Không tải được báo cáo",
    ),

  users: (q: { q?: string; status?: string; role?: string; page: number }) =>
    unwrap(
      client.get<PageResponse<AdminUserRow>>("/api/admin/users", {
        params: { q: q.q || undefined, status: q.status || undefined, role: q.role || undefined, page: q.page, size: 20 },
      }),
      "Không tải được danh sách người dùng",
    ),

  userDetail: (userId: string) =>
    unwrap(client.get<AdminUserDetail>(`/api/admin/users/${userId}`), "Không tải được thông tin người dùng"),

  banUser: (userId: string, days: number | null, reason: string) =>
    unwrap(client.post<null>(`/api/admin/users/${userId}/ban`, { days, reason: reason || null }), "Không khoá được tài khoản"),

  unbanUser: (userId: string) =>
    unwrap(client.post<null>(`/api/admin/users/${userId}/unban`), "Không mở khoá được tài khoản"),

  changeRole: (userId: string, role: AdminUserRole) =>
    unwrap(client.patch<null>(`/api/admin/users/${userId}/role`, { role }), "Không đổi được vai trò"),

  updateReport: (reportId: string, status: ReportStatus) =>
    unwrap(client.patch<AdminReport>(`/api/admin/reports/${reportId}`, { status }), "Không cập nhật được báo cáo"),
});
