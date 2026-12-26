import type { ApiClient } from "../api/api-client";
import { unwrap } from "../api/unwrap";
import type { PageResponse } from "../types/api";
import type {
  AdminOverview,
  AdminPerformance,
  AdminReport,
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

  updateReport: (reportId: string, status: ReportStatus) =>
    unwrap(client.patch<AdminReport>(`/api/admin/reports/${reportId}`, { status }), "Không cập nhật được báo cáo"),
});
