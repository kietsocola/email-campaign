import { api } from "@/lib/api";
import {
  ApiResponse,
  CreateProviderRequest,
  EmailProvider,
  PageResponse,
} from "@/types";

export const providerService = {
  getAll: async (page = 0, size = 10): Promise<PageResponse<EmailProvider>> => {
    const response = await api.get<ApiResponse<PageResponse<EmailProvider>>>(
      "/providers",
      {
        params: { page, size },
      }
    );
    return response.data.data!;
  },

  getActive: async (page = 0, size = 10): Promise<PageResponse<EmailProvider>> => {
    const response = await api.get<ApiResponse<PageResponse<EmailProvider>>>(
      "/providers/active",
      {
        params: { page, size },
      }
    );
    return response.data.data!;
  },

  getDefault: async (): Promise<EmailProvider> => {
    const response = await api.get<ApiResponse<EmailProvider>>("/providers/default");
    return response.data.data!;
  },

  getById: async (id: number): Promise<EmailProvider> => {
    const response = await api.get<ApiResponse<EmailProvider>>(`/providers/${id}`);
    return response.data.data!;
  },

  create: async (data: CreateProviderRequest): Promise<EmailProvider> => {
    const response = await api.post<ApiResponse<EmailProvider>>("/providers", data);
    return response.data.data!;
  },

  setDefault: async (id: number): Promise<EmailProvider> => {
    const response = await api.post<ApiResponse<EmailProvider>>(
      `/providers/${id}/set-default`
    );
    return response.data.data!;
  },

  test: async (id: number): Promise<void> => {
    await api.post(`/providers/${id}/test`);
  },

  update: async (id: number, data: Record<string, unknown>): Promise<EmailProvider> => {
    const response = await api.put<ApiResponse<EmailProvider>>(
      `/providers/${id}`,
      data
    );
    return response.data.data!;
  },

  delete: async (id: number): Promise<void> => {
    await api.delete(`/providers/${id}`);
  },
};
