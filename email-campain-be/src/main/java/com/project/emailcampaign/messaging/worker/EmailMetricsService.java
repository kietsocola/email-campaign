package com.project.emailcampaign.messaging.worker;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

/**
 * Metrics service for email sending operations.
 *
 * Tracks:
 * - Total emails sent/failed/retried
 * - Send latency (min/max/avg)
 * - Error types distribution
 * - Queue depths
 * - Per-campaign statistics
 *
 * This provides observability into the email system health.
 */
@Slf4j
@Service
public class EmailMetricsService {

    // Global counters
    private final LongAdder totalSent = new LongAdder();
    private final LongAdder totalFailed = new LongAdder();
    private final LongAdder totalRetried = new LongAdder();
    private final LongAdder totalPermanentFailed = new LongAdder();
    private final LongAdder totalRateLimited = new LongAdder();

    // Latency tracking
    private final AtomicLong minLatencyMs = new AtomicLong(Long.MAX_VALUE);
    private final AtomicLong maxLatencyMs = new AtomicLong(0);
    private final LongAdder totalLatencyMs = new LongAdder();
    private final LongAdder latencyCount = new LongAdder();

    // Error type distribution
    private final Map<String, LongAdder> errorCounts = new ConcurrentHashMap<>();

    // Per-campaign metrics
    private final Map<Long, CampaignMetrics> campaignMetrics = new ConcurrentHashMap<>();

    // Service start time
    @Getter
    private LocalDateTime startTime;

    @PostConstruct
    public void init() {
        this.startTime = LocalDateTime.now();
        log.info("Email metrics service initialized");
    }

    // Record methods

    public void recordSent(Long campaignId, long latencyMs) {
        totalSent.increment();
        recordLatency(latencyMs);
        getCampaignMetrics(campaignId).recordSent(latencyMs);
    }

    public void recordFailed(Long campaignId, String errorType) {
        totalFailed.increment();
        errorCounts.computeIfAbsent(errorType, k -> new LongAdder()).increment();
        getCampaignMetrics(campaignId).recordFailed();
    }

    public void recordRetried(Long campaignId, int retryCount) {
        totalRetried.increment();
        getCampaignMetrics(campaignId).recordRetried(retryCount);
    }

    public void recordPermanentFailed(Long campaignId, String errorMessage) {
        totalPermanentFailed.increment();
        getCampaignMetrics(campaignId).recordPermanentFailed();
    }

    public void recordRateLimited(Long campaignId) {
        totalRateLimited.increment();
        getCampaignMetrics(campaignId).recordRateLimited();
    }

    private void recordLatency(long latencyMs) {
        totalLatencyMs.add(latencyMs);
        latencyCount.increment();

        // Update min
        long currentMin;
        do {
            currentMin = minLatencyMs.get();
            if (latencyMs >= currentMin) break;
        } while (!minLatencyMs.compareAndSet(currentMin, latencyMs));

        // Update max
        long currentMax;
        do {
            currentMax = maxLatencyMs.get();
            if (latencyMs <= currentMax) break;
        } while (!maxLatencyMs.compareAndSet(currentMax, latencyMs));
    }

    // Getter methods

    public long getTotalSent() {
        return totalSent.sum();
    }

    public long getTotalFailed() {
        return totalFailed.sum();
    }

    public long getTotalRetried() {
        return totalRetried.sum();
    }

    public long getTotalPermanentFailed() {
        return totalPermanentFailed.sum();
    }

    public long getTotalRateLimited() {
        return totalRateLimited.sum();
    }

    public long getMinLatencyMs() {
        long min = minLatencyMs.get();
        return min == Long.MAX_VALUE ? 0 : min;
    }

    public long getMaxLatencyMs() {
        return maxLatencyMs.get();
    }

    public double getAvgLatencyMs() {
        long count = latencyCount.sum();
        if (count == 0) return 0;
        return (double) totalLatencyMs.sum() / count;
    }

    public Map<String, Long> getErrorDistribution() {
        Map<String, Long> result = new ConcurrentHashMap<>();
        errorCounts.forEach((key, value) -> result.put(key, value.sum()));
        return result;
    }

    public CampaignMetrics getCampaignMetrics(Long campaignId) {
        return campaignMetrics.computeIfAbsent(campaignId, id -> new CampaignMetrics(id));
    }

    public void removeCampaignMetrics(Long campaignId) {
        campaignMetrics.remove(campaignId);
    }

    // Summary methods

    public MetricsSummary getSummary() {
        return MetricsSummary.builder()
            .totalSent(getTotalSent())
            .totalFailed(getTotalFailed())
            .totalRetried(getTotalRetried())
            .totalPermanentFailed(getTotalPermanentFailed())
            .totalRateLimited(getTotalRateLimited())
            .minLatencyMs(getMinLatencyMs())
            .maxLatencyMs(getMaxLatencyMs())
            .avgLatencyMs(getAvgLatencyMs())
            .errorDistribution(getErrorDistribution())
            .startTime(startTime)
            .build();
    }

    public void reset() {
        totalSent.reset();
        totalFailed.reset();
        totalRetried.reset();
        totalPermanentFailed.reset();
        totalRateLimited.reset();
        minLatencyMs.set(Long.MAX_VALUE);
        maxLatencyMs.set(0);
        totalLatencyMs.reset();
        latencyCount.reset();
        errorCounts.clear();
        campaignMetrics.clear();
        startTime = LocalDateTime.now();
        log.info("Email metrics reset");
    }

    // Inner classes

    @Getter
    public static class CampaignMetrics {
        private final Long campaignId;
        private final LongAdder sent = new LongAdder();
        private final LongAdder failed = new LongAdder();
        private final LongAdder retried = new LongAdder();
        private final LongAdder permanentFailed = new LongAdder();
        private final LongAdder rateLimited = new LongAdder();
        private final LongAdder totalLatencyMs = new LongAdder();
        private final LongAdder latencyCount = new LongAdder();
        private final Map<Integer, LongAdder> retriesByCount = new ConcurrentHashMap<>();

        public CampaignMetrics(Long campaignId) {
            this.campaignId = campaignId;
        }

        public void recordSent(long latencyMs) {
            sent.increment();
            totalLatencyMs.add(latencyMs);
            latencyCount.increment();
        }

        public void recordFailed() {
            failed.increment();
        }

        public void recordRetried(int retryCount) {
            retried.increment();
            retriesByCount.computeIfAbsent(retryCount, k -> new LongAdder()).increment();
        }

        public void recordPermanentFailed() {
            permanentFailed.increment();
        }

        public void recordRateLimited() {
            rateLimited.increment();
        }

        public long getSentCount() {
            return sent.sum();
        }

        public long getFailedCount() {
            return failed.sum();
        }

        public long getRetriedCount() {
            return retried.sum();
        }

        public double getAvgLatencyMs() {
            long count = latencyCount.sum();
            if (count == 0) return 0;
            return (double) totalLatencyMs.sum() / count;
        }

        public double getSuccessRate() {
            long total = sent.sum() + failed.sum() + permanentFailed.sum();
            if (total == 0) return 100.0;
            return (double) sent.sum() / total * 100;
        }
    }

    @Getter
    @lombok.Builder
    public static class MetricsSummary {
        private final long totalSent;
        private final long totalFailed;
        private final long totalRetried;
        private final long totalPermanentFailed;
        private final long totalRateLimited;
        private final long minLatencyMs;
        private final long maxLatencyMs;
        private final double avgLatencyMs;
        private final Map<String, Long> errorDistribution;
        private final LocalDateTime startTime;

        public double getSuccessRate() {
            long total = totalSent + totalFailed + totalPermanentFailed;
            if (total == 0) return 100.0;
            return (double) totalSent / total * 100;
        }
    }
}
