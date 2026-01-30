import { api } from "@/lib/api";
import { ApiResponse } from "@/types";

export interface CreateCampaignResult {
  campaignId: number;
  campaignName: string;
  recipientCount: number;
  status: string;
}

export interface TestStats {
  fakeSmtp: {
    sentCount: number;
    failedCount: number;
    isHealthy: boolean;
  };
  campaigns: {
    total: number;
    running: number;
    completed: number;
    failed: number;
  };
  emailLogs: {
    pending: number;
    sent: number;
    failed: number;
    retrying: number;
  };
}

export interface StressTestResult {
  campaignCount: number;
  recipientsPerCampaign: number;
  totalEmails: number;
  campaignIds: number[];
}

export interface CampaignStatus {
  campaignId: number;
  campaignName: string;
  campaignStatus: string;
  totalRecipients: number;
  rateLimitPerMinute: number;
  pendingCount: number;
  sentCount: number;
  failedCount: number;
  retryingCount: number;
}

export interface ReprocessResult {
  campaignId: number;
  pendingCount: number;
  queuedForReprocessing: number;
}

export const testService = {
  /**
   * Create a test campaign with N recipients
   */
  createCampaign: async (
    recipientCount: number,
    name: string = "Test Campaign",
    rateLimitPerMinute: number = 100,
    maxRetries: number = 3
  ): Promise<CreateCampaignResult> => {
    const response = await api.post<ApiResponse<CreateCampaignResult>>(
      `/test/campaign/create`,
      null,
      {
        params: { recipientCount, name, rateLimitPerMinute, maxRetries },
      }
    );
    return response.data.data!;
  },

  /**
   * Start a campaign (trigger fanout)
   */
  startCampaign: async (campaignId: number): Promise<CreateCampaignResult> => {
    const response = await api.post<ApiResponse<CreateCampaignResult>>(
      `/test/campaign/${campaignId}/start`
    );
    return response.data.data!;
  },

  /**
   * Create and immediately start a campaign
   */
  quickStartCampaign: async (
    recipientCount: number,
    name: string = "Quick Test",
    rateLimitPerMinute: number = 100
  ): Promise<CreateCampaignResult> => {
    const response = await api.post<ApiResponse<CreateCampaignResult>>(
      `/test/campaign/quick-start`,
      null,
      {
        params: { recipientCount, name, rateLimitPerMinute },
      }
    );
    return response.data.data!;
  },

  /**
   * Get test statistics
   */
  getStats: async (): Promise<TestStats> => {
    const response = await api.get<ApiResponse<TestStats>>(`/test/stats`);
    return response.data.data!;
  },

  /**
   * Reset fake SMTP stats
   */
  resetFakeSmtpStats: async (): Promise<string> => {
    const response = await api.post<ApiResponse<string>>(`/test/reset/fake-smtp`);
    return response.data.data!;
  },

  /**
   * Run stress test - create multiple campaigns
   */
  stressTest: async (
    campaignCount: number = 5,
    recipientsPerCampaign: number = 100
  ): Promise<StressTestResult> => {
    const response = await api.post<ApiResponse<StressTestResult>>(
      `/test/stress-test`,
      null,
      {
        params: { campaignCount, recipientsPerCampaign },
      }
    );
    return response.data.data!;
  },

  /**
   * Cleanup test data
   */
  cleanup: async (deleteAll: boolean = false): Promise<{ emailLogsDeleted: number; campaignsDeleted: number }> => {
    const response = await api.delete<ApiResponse<{ emailLogsDeleted: number; campaignsDeleted: number }>>(
      `/test/cleanup`,
      {
        params: { deleteAll },
      }
    );
    return response.data.data!;
  },

  /**
   * Get campaign status with email counts
   */
  getCampaignStatus: async (campaignId: number): Promise<CampaignStatus> => {
    const response = await api.get<ApiResponse<CampaignStatus>>(
      `/test/campaign/${campaignId}/status`
    );
    return response.data.data!;
  },

  /**
   * Reprocess pending emails for a campaign
   */
  reprocessPending: async (campaignId: number): Promise<ReprocessResult> => {
    const response = await api.post<ApiResponse<ReprocessResult>>(
      `/test/campaign/${campaignId}/reprocess-pending`
    );
    return response.data.data!;
  },
};
