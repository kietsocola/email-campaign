// API Response Types
export interface ApiResponse<T> {
  success: boolean;
  message?: string;
  data?: T;
  timestamp: string;
}

export interface PageResponse<T> {
  content: T[];
  pageNumber: number;
  pageSize: number;
  totalElements: number;
  totalPages: number;
  isFirst: boolean;
  isLast: boolean;
}

// User Types
export type UserRole = "ADMIN" | "MANAGER" | "VIEWER";

export interface User {
  id: number;
  email: string;
  fullName: string;
  role: UserRole;
  isActive: boolean;
  isEmailVerified: boolean;
  emailVerifiedAt?: string;
  lastLoginAt?: string;
  createdAt: string;
  updatedAt: string;
}

export interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  tokenType: string;
  expiresIn: number;
  user: {
    id: number;
    email: string;
    fullName: string;
    role: UserRole;
  };
}

// Campaign Types
export type CampaignStatus =
  | "DRAFT"
  | "SCHEDULED"
  | "RUNNING"
  | "PAUSED"
  | "COMPLETED"
  | "FAILED"
  | "CANCELLED";

export interface Campaign {
  id: number;
  name: string;
  description?: string;
  templateId: number;
  templateName: string;
  status: CampaignStatus;
  scheduledAt?: string;
  startedAt?: string;
  completedAt?: string;
  totalRecipients: number;
  sentCount: number;
  failedCount: number;
  pendingCount: number;
  bouncedCount: number;
  successRate: number;
  completionPercentage: number;
  batchSize: number;
  rateLimitPerMinute: number;
  maxRetries: number;
  createdAt: string;
  updatedAt: string;
}

export interface CreateCampaignRequest {
  name: string;
  description?: string;
  templateId: number;
  recipientIds?: number[];
  recipientFilter?: Record<string, unknown>;
  batchSize?: number;
  rateLimitPerMinute?: number;
  maxRetries?: number;
  preferredProviderId?: number;
  scheduledAt?: string;
}

export interface UpdateCampaignRequest {
  name?: string;
  description?: string;
  batchSize?: number;
  rateLimitPerMinute?: number;
  maxRetries?: number;
  scheduledAt?: string;
}

// Email Template Types
export interface EmailTemplate {
  id: number;
  name: string;
  description?: string;
  subject: string;
  htmlBody: string;
  plainTextBody?: string;
  variables: string[];
  category?: string;
  tags: string[];
  isActive: boolean;
  version: number;
  usageCount: number;
  lastUsedAt?: string;
  createdAt: string;
  updatedAt: string;
}

export interface CreateTemplateRequest {
  name: string;
  description?: string;
  subject: string;
  htmlBody: string;
  plainTextBody?: string;
  category?: string;
  tags?: string[];
}

export interface UpdateTemplateRequest {
  name?: string;
  description?: string;
  subject?: string;
  htmlBody?: string;
  plainTextBody?: string;
  category?: string;
  tags?: string[];
  isActive?: boolean;
}

// Recipient Types
export interface Recipient {
  id: number;
  email: string;
  fullName?: string;
  phone?: string;
  company?: string;
  tags: string[];
  metadata: Record<string, unknown>;
  isActive: boolean;
  isSubscribed: boolean;
  bounceCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface CreateRecipientRequest {
  email: string;
  fullName?: string;
  phone?: string;
  company?: string;
  tags?: string[];
  metadata?: Record<string, unknown>;
}

export interface UpdateRecipientRequest {
  fullName?: string;
  phone?: string;
  company?: string;
  tags?: string[];
  metadata?: Record<string, unknown>;
  isActive?: boolean;
  isSubscribed?: boolean;
}

export interface ImportResult {
  totalRows: number;
  successCount: number;
  duplicateCount: number;
  errorCount: number;
  errors: Array<{ row: string; email: string; error: string }>;
}

// Email Provider Types
export type ProviderType = "SMTP" | "MAILGUN" | "SENDGRID" | "AWS_SES";

export interface EmailProvider {
  id: number;
  name: string;
  type: ProviderType;
  description?: string;
  host?: string;
  port?: number;
  username?: string;
  fromEmail?: string;
  fromName?: string;
  tlsEnabled: boolean;
  isActive: boolean;
  isDefault: boolean;
  priority: number;
  rateLimitPerMinute: number;
  rateLimitPerHour: number;
  rateLimitPerDay: number;
  dailyLimit: number;
  hourlyLimit: number;
  perMinuteLimit: number;
  dailyQuota?: number;
  dailySentCount: number;
  sentCount: number;
  failedCount: number;
  lastHealthCheckStatus?: string;
  lastHealthCheckAt?: string;
  lastUsedAt?: string;
  createdAt: string;
  updatedAt: string;
}

export interface CreateProviderRequest {
  name: string;
  type: ProviderType;
  description?: string;
  config: Record<string, unknown>;
  isDefault?: boolean;
  priority?: number;
  rateLimitPerMinute?: number;
  rateLimitPerHour?: number;
  rateLimitPerDay?: number;
  dailyQuota?: number;
}

// Email Log Types
export type EmailStatus =
  | "PENDING"
  | "QUEUED"
  | "SENT"
  | "FAILED"
  | "RETRYING"
  | "BOUNCED";

export interface EmailLog {
  id: number;
  campaignId: number;
  campaignName: string;
  recipientEmail: string;
  subject?: string;
  status: EmailStatus;
  providerName?: string;
  providerMessageId?: string;
  retryCount: number;
  errorMessage?: string;
  errorCode?: string;
  queuedAt?: string;
  sentAt?: string;
  failedAt?: string;
  createdAt: string;
}

// Dashboard Types
export interface DashboardStats {
  totalCampaigns: number;
  activeCampaigns: number;
  totalRecipients: number;
  totalEmailsSent: number;
  totalEmailsFailed: number;
  overallSuccessRate: number;
}

// Metrics Types
export interface MetricsSummary {
  totalSent: number;
  totalFailed: number;
  totalRetried: number;
  totalPermanentFailed: number;
  totalRateLimited: number;
  minLatencyMs: number;
  maxLatencyMs: number;
  avgLatencyMs: number;
  errorDistribution: Record<string, number>;
  startTime: string;
  successRate: number;
}

export interface CampaignMetrics {
  campaignId: number;
  sent: number;
  failed: number;
  retried: number;
  avgLatencyMs: number;
  successRate: number;
}

export interface MetricsConfig {
  globalRateLimiter: {
    enabled: boolean;
    currentRate: number;
    acquiredCount: number;
    waitedCount: number;
  };
  fanoutPacing: {
    enabled: boolean;
    ratePerSecond: number;
    burstSize: number;
    totalQueued: number;
    totalBatches: number;
  };
}
