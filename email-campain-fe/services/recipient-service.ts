import { api } from "@/lib/api";
import {
  ApiResponse,
  CreateRecipientRequest,
  ImportResult,
  PageResponse,
  Recipient,
  UpdateRecipientRequest,
} from "@/types";

export const recipientService = {
  getAll: async (
    page = 0,
    size = 10,
    sortBy = "id",
    direction = "DESC"
  ): Promise<PageResponse<Recipient>> => {
    const response = await api.get<ApiResponse<PageResponse<Recipient>>>(
      "/recipients",
      {
        params: { page, size, sortBy, direction },
      }
    );
    return response.data.data!;
  },

  search: async (
    keyword: string,
    page = 0,
    size = 10
  ): Promise<PageResponse<Recipient>> => {
    const response = await api.get<ApiResponse<PageResponse<Recipient>>>(
      "/recipients/search",
      {
        params: { keyword, page, size },
      }
    );
    return response.data.data!;
  },

  getById: async (id: number): Promise<Recipient> => {
    const response = await api.get<ApiResponse<Recipient>>(`/recipients/${id}`);
    return response.data.data!;
  },

  create: async (data: CreateRecipientRequest): Promise<Recipient> => {
    const response = await api.post<ApiResponse<Recipient>>("/recipients", data);
    return response.data.data!;
  },

  update: async (id: number, data: UpdateRecipientRequest): Promise<Recipient> => {
    const response = await api.put<ApiResponse<Recipient>>(
      `/recipients/${id}`,
      data
    );
    return response.data.data!;
  },

  delete: async (id: number): Promise<void> => {
    await api.delete(`/recipients/${id}`);
  },

  import: async (file: File, defaultTags?: string[]): Promise<ImportResult> => {
    const formData = new FormData();
    formData.append("file", file);
    if (defaultTags) {
      formData.append("defaultTags", defaultTags.join(","));
    }

    const response = await api.post<ApiResponse<ImportResult>>(
      "/recipients/import",
      formData,
      {
        headers: {
          "Content-Type": "multipart/form-data",
        },
      }
    );
    return response.data.data!;
  },

  export: async (recipientIds?: number[]): Promise<Blob> => {
    const response = await api.get("/recipients/export", {
      params: { recipientIds: recipientIds?.join(",") },
      responseType: "blob",
    });
    return response.data;
  },
};
