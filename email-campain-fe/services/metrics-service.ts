import { api } from "@/lib/api";
import { ApiResponse, MetricsSummary, CampaignMetrics, MetricsConfig } from "@/types";

export const metricsService = {
  /**
   * Get overall metrics summary
   */
  getSummary: async (): Promise<MetricsSummary> => {
    const response = await api.get<ApiResponse<MetricsSummary>>("/metrics/summary");
    return response.data.data!;
  },

  /**
   * Get metrics for a specific campaign
   */
  getCampaignMetrics: async (campaignId: number): Promise<CampaignMetrics> => {
    const response = await api.get<ApiResponse<CampaignMetrics>>(`/metrics/campaign/${campaignId}`);
    return response.data.data!;
  },

  /**
   * Get current system configuration
   */
  getConfig: async (): Promise<MetricsConfig> => {
    const response = await api.get<ApiResponse<MetricsConfig>>("/metrics/config");
    return response.data.data!;
  },

  /**
   * Reset all metrics
   */
  resetMetrics: async (): Promise<string> => {
    const response = await api.post<ApiResponse<string>>("/metrics/reset");
    return response.data.data!;
  },

  /**
   * Update global rate limit
   */
  updateGlobalRateLimit: async (emailsPerMinute: number): Promise<string> => {
    const response = await api.post<ApiResponse<string>>(
      `/metrics/config/global-rate-limit?emailsPerMinute=${emailsPerMinute}`
    );
    return response.data.data!;
  },

  /**
   * Update fanout pacing rate
   */
  updateFanoutRate: async (messagesPerSecond: number): Promise<string> => {
    const response = await api.post<ApiResponse<string>>(
      `/metrics/config/fanout-rate?messagesPerSecond=${messagesPerSecond}`
    );
    return response.data.data!;
  },

  /**
   * Toggle global rate limiting
   */
  toggleGlobalRateLimit: async (enabled: boolean): Promise<string> => {
    const response = await api.post<ApiResponse<string>>(
      `/metrics/config/global-rate-limit/toggle?enabled=${enabled}`
    );
    return response.data.data!;
  },

  /**
   * Toggle fanout pacing
   */
  toggleFanoutPacing: async (enabled: boolean): Promise<string> => {
    const response = await api.post<ApiResponse<string>>(
      `/metrics/config/fanout-pacing/toggle?enabled=${enabled}`
    );
    return response.data.data!;
  },
};
