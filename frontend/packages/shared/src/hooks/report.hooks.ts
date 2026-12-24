import { useMutation } from "@tanstack/react-query";

import type { ApiClient } from "../api/api-client";
import { createReportService } from "../services/report.service";

export const createReportHooks = (client: ApiClient) => {
  const service = createReportService(client);

  const useCreateReport = () => useMutation({ mutationFn: service.create });

  return { useCreateReport };
};