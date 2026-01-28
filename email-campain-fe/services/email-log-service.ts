import { api } from "@/lib/api";
import { ApiResponse, EmailLog, PageResponse } from "@/types";

export const emailLogService = {
  getByCampaign: async (
    campaignId: number,
    page = 0,
    size = 10,
    sortBy = "createdAt",
    direction = "DESC"
  ): Promise<PageResponse<EmailLog>> => {
    const response = await api.get<ApiResponse<PageResponse<EmailLog>>>(
      `/email-logs/campaign/${campaignId}`,
      {
        params: { page, size, sortBy, direction },
      }
    );
    return response.data.data!;
  },

  getByStatus: async (
    status: string,
    page = 0,
    size = 10
  ): Promise<PageResponse<EmailLog>> => {
    const response = await api.get<ApiResponse<PageResponse<EmailLog>>>(
      `/email-logs/status/${status}`,
      {
        params: { page, size },
      }
    );
    return response.data.data!;
  },

  getByCampaignAndStatus: async (
    campaignId: number,
    status: string,
    page = 0,
    size = 10
  ): Promise<PageResponse<EmailLog>> => {
    const response = await api.get<ApiResponse<PageResponse<EmailLog>>>(
      `/email-logs/campaign/${campaignId}/status/${status}`,
      {
        params: { page, size },
      }
    );
    return response.data.data!;
  },

  getById: async (id: number): Promise<EmailLog> => {
    const response = await api.get<ApiResponse<EmailLog>>(`/email-logs/${id}`);
    return response.data.data!;
  },

  retry: async (id: number): Promise<void> => {
    await api.post(`/email-logs/${id}/retry`);
  },
};
