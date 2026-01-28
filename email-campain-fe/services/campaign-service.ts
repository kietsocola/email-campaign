import { api } from "@/lib/api";
import {
  ApiResponse,
  Campaign,
  CreateCampaignRequest,
  PageResponse,
  UpdateCampaignRequest,
} from "@/types";

export const campaignService = {
  getAll: async (
    page = 0,
    size = 10,
    sortBy = "createdAt",
    direction = "DESC"
  ): Promise<PageResponse<Campaign>> => {
    const response = await api.get<ApiResponse<PageResponse<Campaign>>>("/campaigns", {
      params: { page, size, sortBy, direction },
    });
    return response.data.data!;
  },

  getByStatus: async (
    status: string,
    page = 0,
    size = 10
  ): Promise<PageResponse<Campaign>> => {
    const response = await api.get<ApiResponse<PageResponse<Campaign>>>(
      `/campaigns/status/${status}`,
      {
        params: { page, size },
      }
    );
    return response.data.data!;
  },

  search: async (
    keyword: string,
    page = 0,
    size = 10
  ): Promise<PageResponse<Campaign>> => {
    const response = await api.get<ApiResponse<PageResponse<Campaign>>>(
      "/campaigns/search",
      {
        params: { keyword, page, size },
      }
    );
    return response.data.data!;
  },

  getById: async (id: number): Promise<Campaign> => {
    const response = await api.get<ApiResponse<Campaign>>(`/campaigns/${id}`);
    return response.data.data!;
  },

  create: async (data: CreateCampaignRequest): Promise<Campaign> => {
    const response = await api.post<ApiResponse<Campaign>>("/campaigns", data);
    return response.data.data!;
  },

  update: async (id: number, data: UpdateCampaignRequest): Promise<Campaign> => {
    const response = await api.put<ApiResponse<Campaign>>(`/campaigns/${id}`, data);
    return response.data.data!;
  },

  delete: async (id: number): Promise<void> => {
    await api.delete(`/campaigns/${id}`);
  },

  schedule: async (id: number, scheduledAt: string): Promise<Campaign> => {
    const response = await api.post<ApiResponse<Campaign>>(
      `/campaigns/${id}/schedule`,
      null,
      {
        params: { scheduledAt },
      }
    );
    return response.data.data!;
  },

  send: async (id: number): Promise<Campaign> => {
    const response = await api.post<ApiResponse<Campaign>>(`/campaigns/${id}/send`);
    return response.data.data!;
  },

  pause: async (id: number): Promise<Campaign> => {
    const response = await api.post<ApiResponse<Campaign>>(`/campaigns/${id}/pause`);
    return response.data.data!;
  },

  resume: async (id: number): Promise<Campaign> => {
    const response = await api.post<ApiResponse<Campaign>>(`/campaigns/${id}/resume`);
    return response.data.data!;
  },

  cancel: async (id: number): Promise<Campaign> => {
    const response = await api.post<ApiResponse<Campaign>>(`/campaigns/${id}/cancel`);
    return response.data.data!;
  },

  reprocess: async (id: number): Promise<number> => {
    const response = await api.post<ApiResponse<number>>(`/campaigns/${id}/reprocess`);
    return response.data.data!;
  },
};
