import { keepPreviousData, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";

import type { ApiClient } from "../api/api-client";
import { createAdminService } from "../services/admin.service";
import type { PerfRange, ReportStatus } from "../types/admin";

export const adminKeys = {
  all: ["admin"] as const,
  overview: () => [...adminKeys.all, "overview"] as const,
  performance: (range: PerfRange) => [...adminKeys.all, "performance", range] as const,
  requests: (kind: string, before?: string) => [...adminKeys.all, "requests", kind, before ?? ""] as const,
  audit: (page: number, action?: string) => [...adminKeys.all, "audit", page, action ?? ""] as const,
  reports: (status: ReportStatus, page: number) => [...adminKeys.all, "reports", status, page] as const,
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

  return { useAdminOverview, useAdminPerformance, useAdminRequests, useAuditLogs, useAdminReports, useUpdateReport };
};
