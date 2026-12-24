import type { ApiClient } from "../api/api-client";
import { unwrapVoid } from "../api/unwrap";
import type { ReportCreateRequest } from "../types/report";

export const createReportService = (client: ApiClient) => ({
  // POST /api/reports — báo cáo lại cùng nội dung vẫn trả thành công (không tạo bản trùng)
  create: (body: ReportCreateRequest) =>
    unwrapVoid(client.post<null>("/api/reports", body), "Không thể gửi báo cáo"),
});