package com.project.emailcampaign.controller;

import com.project.emailcampaign.dto.response.ApiResponse;
import com.project.emailcampaign.messaging.worker.EmailMetricsService;
import com.project.emailcampaign.messaging.worker.FanoutPacingService;
import com.project.emailcampaign.messaging.worker.GlobalRateLimiterService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Controller for email system metrics and monitoring.
 *
 * Endpoints:
 * - GET /api/v1/metrics/summary - Get overall metrics summary
 * - GET /api/v1/metrics/campaign/{id} - Get metrics for specific campaign
 * - GET /api/v1/metrics/config - Get current configuration
 * - POST /api/v1/metrics/reset - Reset metrics
 */
@RestController
@RequestMapping("/api/v1/metrics")
@RequiredArgsConstructor
public class MetricsController {

    private final EmailMetricsService metricsService;
    private final GlobalRateLimiterService globalRateLimiter;
    private final FanoutPacingService fanoutPacing;

    /**
     * Get overall metrics summary.
     */
    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<EmailMetricsService.MetricsSummary>> getSummary() {
        EmailMetricsService.MetricsSummary summary = metricsService.getSummary();
        return ResponseEntity.ok(ApiResponse.success(summary));
    }

    /**
     * Get metrics for a specific campaign.
     */
    @GetMapping("/campaign/{campaignId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCampaignMetrics(
            @PathVariable Long campaignId) {

        EmailMetricsService.CampaignMetrics metrics = metricsService.getCampaignMetrics(campaignId);

        Map<String, Object> result = new HashMap<>();
        result.put("campaignId", campaignId);
        result.put("sent", metrics.getSentCount());
        result.put("failed", metrics.getFailedCount());
        result.put("retried", metrics.getRetriedCount());
        result.put("avgLatencyMs", metrics.getAvgLatencyMs());
        result.put("successRate", metrics.getSuccessRate());

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Get current system configuration.
     */
    @GetMapping("/config")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getConfig() {
        Map<String, Object> config = new HashMap<>();

        // Global rate limiter config
        config.put("globalRateLimiter", Map.of(
            "enabled", globalRateLimiter.isEnabled(),
            "currentRate", globalRateLimiter.getCurrentRate(),
            "acquiredCount", globalRateLimiter.getAcquiredCount(),
            "waitedCount", globalRateLimiter.getWaitedCount()
        ));

        // Fanout pacing config
        config.put("fanoutPacing", Map.of(
            "enabled", fanoutPacing.isEnabled(),
            "ratePerSecond", fanoutPacing.getRatePerSecond(),
            "burstSize", fanoutPacing.getBurstSize(),
            "totalQueued", fanoutPacing.getTotalQueued(),
            "totalBatches", fanoutPacing.getTotalBatches()
        ));

        return ResponseEntity.ok(ApiResponse.success(config));
    }

    /**
     * Reset all metrics.
     */
    @PostMapping("/reset")
    public ResponseEntity<ApiResponse<String>> resetMetrics() {
        metricsService.reset();
        globalRateLimiter.resetMetrics();
        fanoutPacing.resetMetrics();

        return ResponseEntity.ok(ApiResponse.success("Metrics reset successfully"));
    }

    /**
     * Update global rate limit dynamically.
     */
    @PostMapping("/config/global-rate-limit")
    public ResponseEntity<ApiResponse<String>> updateGlobalRateLimit(
            @RequestParam int emailsPerMinute) {

        globalRateLimiter.setRatePerMinute(emailsPerMinute);

        return ResponseEntity.ok(ApiResponse.success(
            "Global rate limit updated to " + emailsPerMinute + " emails/minute"));
    }

    /**
     * Update fanout pacing rate dynamically.
     */
    @PostMapping("/config/fanout-rate")
    public ResponseEntity<ApiResponse<String>> updateFanoutRate(
            @RequestParam int messagesPerSecond) {

        fanoutPacing.setRatePerSecond(messagesPerSecond);

        return ResponseEntity.ok(ApiResponse.success(
            "Fanout pacing rate updated to " + messagesPerSecond + " messages/second"));
    }

    /**
     * Enable/disable global rate limiting.
     */
    @PostMapping("/config/global-rate-limit/toggle")
    public ResponseEntity<ApiResponse<String>> toggleGlobalRateLimit(
            @RequestParam boolean enabled) {

        globalRateLimiter.setEnabled(enabled);

        return ResponseEntity.ok(ApiResponse.success(
            "Global rate limiter " + (enabled ? "enabled" : "disabled")));
    }

    /**
     * Enable/disable fanout pacing.
     */
    @PostMapping("/config/fanout-pacing/toggle")
    public ResponseEntity<ApiResponse<String>> toggleFanoutPacing(
            @RequestParam boolean enabled) {

        fanoutPacing.setEnabled(enabled);

        return ResponseEntity.ok(ApiResponse.success(
            "Fanout pacing " + (enabled ? "enabled" : "disabled")));
    }
}
