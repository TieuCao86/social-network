import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";

import type { ApiClient } from "../api/api-client";
import { createAdminService } from "../services/admin.service";
import type { AdminUserRole, PerfRange, ReportStatus } from "../types/admin";

export const adminKeys = {
  all: ["admin"] as const,
  overview: () => [...adminKeys.all, "overview"] as const,
  performance: (range: PerfRange) => [...adminKeys.all, "performance", range] as const,
  requests: (kind: string, before?: string) => [...adminKeys.all, "requests", kind, before ?? ""] as const,
  audit: (page: number, action?: string) => [...adminKeys.all, "audit", page, action ?? ""] as const,
  reports: (status: ReportStatus, page: number) => [...adminKeys.all, "reports", status, page] as const,
  users: (q: string, status: string, role: string, page: number) => [...adminKeys.all, "users", q, status, role, page] as const,
  user: (id: string) => [...adminKeys.all, "user", id] as const,
};

export const createAdminHooks = (client: ApiClient) => {
  const service = createAdminService(client);

  const useAdminOverview = () =>
    useQuery({ queryKey: adminKeys.overview(), queryFn: service.overview, staleTime: 60_000 });

  /** Tự làm mới mỗi phút (số liệu chốt theo phút) */
  const useAdminPerformance = (range: PerfRange) =>
    useQuery({
      queryKey: adminKeys.performance(range),
      queryFn: () => service.performance(range),
      refetchInterval: 60_000,
      placeholderData: keepPreviousData,
    });

  const useAdminRequests = (kind: "ALL" | "SLOW" | "ERROR", before?: string) =>
    useQuery({ queryKey: adminKeys.requests(kind, before), queryFn: () => service.requests(kind, before) });

  const useAuditLogs = (page: number, action?: string) =>
    useQuery({
      queryKey: adminKeys.audit(page, action),
      queryFn: () => service.auditLogs(page, action),
      placeholderData: keepPreviousData,
    });

  const useAdminReports = (status: ReportStatus, page: number) =>
    useQuery({
      queryKey: adminKeys.reports(status, page),
      queryFn: () => service.reports(status, page),
      placeholderData: keepPreviousData,
    });

  const useUpdateReport = () => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: ({ reportId, status }: { reportId: string; status: ReportStatus }) =>
        service.updateReport(reportId, status),
      onSuccess: () => qc.invalidateQueries({ queryKey: adminKeys.all }),
    });
  };

  const useAdminUsers = (q: string, status: string, role: string, page: number) =>
    useQuery({
      queryKey: adminKeys.users(q, status, role, page),
      queryFn: () => service.users({ q, status, role, page }),
      placeholderData: keepPreviousData,
    });

  const useAdminUser = (id?: string | null) =>
    useQuery({ queryKey: adminKeys.user(id ?? ""), queryFn: () => service.userDetail(id!), enabled: !!id });

  /** Khoá / mở khoá / đổi vai trò, xong thì tải lại danh sách + nhật ký */
  const useModerateUser = () => {
    const qc = useQueryClient();
    return useMutation({
      mutationFn: (a:
        | { kind: "ban"; userId: string; days: number | null; reason: string }
        | { kind: "unban"; userId: string }
        | { kind: "role"; userId: string; role: AdminUserRole }) =>
        a.kind === "ban"
          ? service.banUser(a.userId, a.days, a.reason)
          : a.kind === "unban"
            ? service.unbanUser(a.userId)
            : service.changeRole(a.userId, a.role),
      onSuccess: () => qc.invalidateQueries({ queryKey: adminKeys.all }),
    });
  };

  return { useAdminUsers, useAdminUser, useModerateUser, useAdminOverview, useAdminPerformance, useAdminRequests, useAuditLogs, useAdminReports, useUpdateReport };
};
