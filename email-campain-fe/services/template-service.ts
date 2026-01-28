import { api } from "@/lib/api";
import {
  ApiResponse,
  CreateTemplateRequest,
  EmailTemplate,
  PageResponse,
  UpdateTemplateRequest,
} from "@/types";

export const templateService = {
  getAll: async (
    page = 0,
    size = 10,
    sortBy = "id",
    direction = "DESC"
  ): Promise<PageResponse<EmailTemplate>> => {
    const response = await api.get<ApiResponse<PageResponse<EmailTemplate>>>(
      "/templates",
      {
        params: { page, size, sortBy, direction },
      }
    );
    return response.data.data!;
  },

  getActive: async (page = 0, size = 10): Promise<PageResponse<EmailTemplate>> => {
    const response = await api.get<ApiResponse<PageResponse<EmailTemplate>>>(
      "/templates/active",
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
  ): Promise<PageResponse<EmailTemplate>> => {
    const response = await api.get<ApiResponse<PageResponse<EmailTemplate>>>(
      "/templates/search",
      {
        params: { keyword, page, size },
      }
    );
    return response.data.data!;
  },

  getById: async (id: number): Promise<EmailTemplate> => {
    const response = await api.get<ApiResponse<EmailTemplate>>(`/templates/${id}`);
    return response.data.data!;
  },

  create: async (data: CreateTemplateRequest): Promise<EmailTemplate> => {
    const response = await api.post<ApiResponse<EmailTemplate>>("/templates", data);
    return response.data.data!;
  },

  update: async (id: number, data: UpdateTemplateRequest): Promise<EmailTemplate> => {
    const response = await api.put<ApiResponse<EmailTemplate>>(
      `/templates/${id}`,
      data
    );
    return response.data.data!;
  },

  delete: async (id: number): Promise<void> => {
    await api.delete(`/templates/${id}`);
  },

  clone: async (id: number, newName: string): Promise<EmailTemplate> => {
    const response = await api.post<ApiResponse<EmailTemplate>>(
      `/templates/${id}/clone`,
      null,
      {
        params: { newName },
      }
    );
    return response.data.data!;
  },

  preview: async (
    id: number,
    variables: Record<string, unknown>
  ): Promise<string> => {
    const response = await api.post<ApiResponse<string>>(
      `/templates/${id}/preview`,
      variables
    );
    return response.data.data!;
  },
};
