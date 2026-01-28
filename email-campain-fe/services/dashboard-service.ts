import { api } from "@/lib/api";
import { ApiResponse, DashboardStats } from "@/types";

export const dashboardService = {
  getStats: async (): Promise<DashboardStats> => {
    const response = await api.get<ApiResponse<DashboardStats>>("/dashboard/stats");
    return response.data.data!;
  },
};
