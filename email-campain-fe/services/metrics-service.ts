import { api } from "@/lib/api";
import { ApiResponse } from "@/types";

// Types for new Performance API
export interface PerformanceDashboard {
  system: SystemInfo;
  emails: EmailMetricsSummary;
  database: DatabaseStats;
  queue: QueueStats;
  jvm: JvmStats;
  connectionPool: ConnectionPoolStats;
}

export interface SystemInfo {
  startTime: string;
  uptime: string;
  javaVersion: string;
  availableProcessors: number;
}

export interface EmailMetricsSummary {
  totalSent: number;
  totalFailed: number;
  totalRetried: number;
  totalPermanentFailed: number;
  totalFanout: number;
  currentQueueDepth: number;
  activeWorkers: number;
  avgSmtpLatencyMs: number;
  p95SmtpLatencyMs: number;
  p99SmtpLatencyMs: number;
  avgQueueWaitMs: number;
  p95QueueWaitMs: number;
  avgEndToEndMs: number;
  p95EndToEndMs: number;
  avgDbQueryMs: number;
  totalDbQueries: number;
  throughputPerSecond: number;
  successRate: number;
}

export interface DatabaseStats {
  totalQueries: number;
  avgQueryTimeMs: number;
  queryTimer: TimerStats;
}

export interface QueueStats {
  currentDepth: number;
  totalEnqueued: number;
  enqueueTimer: TimerStats;
  waitTimer: TimerStats;
}

export interface JvmStats {
  heapUsedMB: number;
  heapMaxMB: number;
  heapCommittedMB: number;
  nonHeapUsedMB: number;
  threadCount: number;
  peakThreadCount: number;
  availableProcessors: number;
}

export interface ConnectionPoolStats {
  activeConnections?: number;
  idleConnections?: number;
  pendingConnections?: number;
  maxConnections?: number;
  avgAcquireTimeMs?: number;
}

export interface TimerStats {
  count: number;
  avgMs: string;
  maxMs: string;
  totalMs: string;
  percentiles?: Record<string, string>;
}

export interface BenchmarkReport {
  reportGeneratedAt: string;
  systemUptime: string;
  throughput: ThroughputMetrics;
  latency: LatencyMetrics;
  reliability: ReliabilityMetrics;
  resources: ResourceMetrics;
  database: DatabaseMetrics;
  assessment: AssessmentMetrics;
}

export interface ThroughputMetrics {
  emailsSentPerSecond: string;
  emailsSentPerMinute: string;
  peakThroughput: string;
}

export interface LatencyMetrics {
  smtp_avg_ms: string;
  smtp_p95_ms: string;
  smtp_p99_ms: string;
  queue_wait_avg_ms: string;
  queue_wait_p95_ms: string;
  end_to_end_avg_ms: string;
  end_to_end_p95_ms: string;
  db_query_avg_ms: string;
}

export interface ReliabilityMetrics {
  successRate: string;
  totalSent: number;
  totalFailed: number;
  totalRetried: number;
  totalPermanentFailed: number;
}

export interface ResourceMetrics {
  activeWorkers: number;
  currentQueueDepth: number;
  totalDbQueries: number;
  heapUsedMB: number;
  heapMaxMB: number;
  threadCount: number;
}

export interface DatabaseMetrics {
  totalQueries: number;
  avgQueryTimeMs: string;
  activeConnections?: number;
  idleConnections?: number;
  maxConnections?: number;
}

export interface AssessmentMetrics {
  overallStatus: "EXCELLENT" | "GOOD" | "ACCEPTABLE" | "NEEDS_IMPROVEMENT";
  latencyStatus: "EXCELLENT" | "GOOD" | "ACCEPTABLE" | "SLOW";
  throughputStatus: "HIGH" | "MEDIUM" | "LOW";
}

export interface ErrorMetrics {
  totalFailed: number;
  totalRetried: number;
  totalPermanentFailed: number;
  byType: Record<string, number>;
  retryAttempts: Record<string, number>;
  permanentFailureReasons: Record<string, number>;
}

export interface EmailDetailedMetrics {
  summary: EmailMetricsSummary;
  statusCounts: Record<string, number>;
  latency: {
    smtp: TimerStats;
    queueWait: TimerStats;
    endToEnd: TimerStats;
    fanout: TimerStats;
  };
}

export const metricsService = {
  /**
   * Get comprehensive performance dashboard
   */
  getDashboard: async (): Promise<PerformanceDashboard> => {
    const response = await api.get<ApiResponse<PerformanceDashboard>>("/performance/dashboard");
    return response.data.data!;
  },

  /**
   * Get benchmark report for proving system performance
   */
  getBenchmark: async (): Promise<BenchmarkReport> => {
    const response = await api.get<ApiResponse<BenchmarkReport>>("/performance/benchmark");
    return response.data.data!;
  },

  /**
   * Get email-specific metrics
   */
  getEmailMetrics: async (): Promise<EmailDetailedMetrics> => {
    const response = await api.get<ApiResponse<EmailDetailedMetrics>>("/performance/emails");
    return response.data.data!;
  },

  /**
   * Get throughput metrics
   */
  getThroughput: async (): Promise<Record<string, unknown>> => {
    const response = await api.get<ApiResponse<Record<string, unknown>>>("/performance/throughput");
    return response.data.data!;
  },

  /**
   * Get latency metrics with percentiles
   */
  getLatency: async (): Promise<Record<string, TimerStats>> => {
    const response = await api.get<ApiResponse<Record<string, TimerStats>>>("/performance/latency");
    return response.data.data!;
  },

  /**
   * Get database performance metrics
   */
  getDatabase: async (): Promise<Record<string, unknown>> => {
    const response = await api.get<ApiResponse<Record<string, unknown>>>("/performance/database");
    return response.data.data!;
  },

  /**
   * Get queue metrics
   */
  getQueue: async (): Promise<QueueStats> => {
    const response = await api.get<ApiResponse<QueueStats>>("/performance/queue");
    return response.data.data!;
  },

  /**
   * Get error distribution
   */
  getErrors: async (): Promise<ErrorMetrics> => {
    const response = await api.get<ApiResponse<ErrorMetrics>>("/performance/errors");
    return response.data.data!;
  },

  /**
   * Reset all metrics (for testing)
   */
  resetMetrics: async (): Promise<string> => {
    const response = await api.post<ApiResponse<string>>("/performance/reset");
    return response.data.data!;
  },
};
