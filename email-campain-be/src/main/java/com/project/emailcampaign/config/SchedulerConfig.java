package com.project.emailcampaign.config;

import com.project.emailcampaign.messaging.worker.EmailMetricsService;
import com.project.emailcampaign.service.CampaignService;
import com.project.emailcampaign.service.EmailLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Scheduler configuration for periodic tasks.
 *
 * Tasks:
 * 1. Process scheduled campaigns (every 1 minute)
 * 2. Process retry queue with backoff check (every 30 seconds)
 * 3. Process stuck pending emails (every 5 minutes)
 * 4. Log metrics summary (every 1 minute)
 */
@Slf4j
@Configuration
@EnableScheduling
@RequiredArgsConstructor
public class SchedulerConfig {

    private final CampaignService campaignService;
    private final EmailLogService emailLogService;
    private final EmailMetricsService metricsService;

    /**
     * Check for scheduled campaigns every minute.
     */
    @Scheduled(fixedRate = 60000) // 1 minute
    public void processScheduledCampaigns() {
        log.debug("Running scheduled campaign processor");
        try {
            campaignService.processScheduledCampaigns();
        } catch (Exception e) {
            log.error("Error processing scheduled campaigns", e);
        }
    }

    /**
     * Process retry queue every 30 seconds.
     *
     * This checks for emails that:
     * 1. Have status = RETRYING
     * 2. Have nextRetryAt <= now (respects exponential backoff)
     *
     * By checking every 30 seconds with proper nextRetryAt,
     * we ensure retries happen at the correct time with jitter.
     */
    @Scheduled(fixedRate = 30000) // 30 seconds
    public void processRetryQueue() {
        log.debug("Running retry queue processor");
        try {
            int processed = emailLogService.processRetryQueue();
            if (processed > 0) {
                log.info("Processed {} retry emails", processed);
            }
        } catch (Exception e) {
            log.error("Error processing retry queue", e);
        }
    }

    /**
     * Auto-detect and reprocess stuck pending emails every 5 minutes.
     */
    @Scheduled(fixedRate = 300000) // 5 minutes
    public void processStuckPendingEmails() {
        log.debug("Running stuck pending emails processor");
        try {
            campaignService.processStuckPendingEmails();
        } catch (Exception e) {
            log.error("Error processing stuck pending emails", e);
        }
    }

    /**
     * Log metrics summary every minute for observability.
     */
    @Scheduled(fixedRate = 60000) // 1 minute
    public void logMetricsSummary() {
        try {
            EmailMetricsService.MetricsSummary summary = metricsService.getSummary();

            if (summary.getTotalSent() > 0 || summary.getTotalFailed() > 0) {
                log.info("=== Email Metrics Summary ===");
                log.info("Sent: {}, Failed: {}, Retried: {}, Permanent Failed: {}",
                    summary.getTotalSent(),
                    summary.getTotalFailed(),
                    summary.getTotalRetried(),
                    summary.getTotalPermanentFailed());
                log.info("Success Rate: {}%, Avg Latency: {}ms",
                    String.format("%.1f", summary.getSuccessRate()),
                    String.format("%.1f", summary.getAvgLatencyMs()));

                if (!summary.getErrorDistribution().isEmpty()) {
                    log.info("Error Distribution: {}", summary.getErrorDistribution());
                }
            }
        } catch (Exception e) {
            log.error("Error logging metrics summary", e);
        }
    }
}
