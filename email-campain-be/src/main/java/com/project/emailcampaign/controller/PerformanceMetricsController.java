package com.project.emailcampaign.controller;

import com.project.emailcampaign.dto.response.ApiResponse;
import com.project.emailcampaign.enums.EmailStatus;
import com.project.emailcampaign.metrics.EmailCampaignMetrics;
import com.project.emailcampaign.repository.CampaignRepository;
import com.project.emailcampaign.repository.EmailLogRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.search.Search;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.ThreadMXBean;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Performance Metrics Controller.
 *
 * Provides comprehensive metrics for proving system performance:
 * - Throughput (emails/second)
 * - Latency (SMTP, queue, end-to-end)
 * - Success rates
 * - Resource utilization
 * - Database performance
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/performance")
@RequiredArgsConstructor
public class PerformanceMetricsController {

    private final EmailCampaignMetrics campaignMetrics;
    private final MeterRegistry meterRegistry;
    private final EmailLogRepository emailLogRepository;
    private final CampaignRepository campaignRepository;

    private final Instant startTime = Instant.now();

    /**
     * Get comprehensive performance dashboard.
     */
    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDashboard() {
        Map<String, Object> dashboard = new LinkedHashMap<>();

        // System info
        dashboard.put("system", getSystemInfo());

        // Email metrics summary
        dashboard.put("emails", campaignMetrics.getSummary());

        // Database stats
        dashboard.put("database", getDatabaseStats());

        // Queue stats
        dashboard.put("queue", getQueueStats());

        // JVM stats
        dashboard.put("jvm", getJvmStats());

        // Connection pool stats
        dashboard.put("connectionPool", getHikariStats());

        return ResponseEntity.ok(ApiResponse.success(dashboard));
    }

    /**
     * Get email-specific metrics.
     */
    @GetMapping("/emails")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getEmailMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>();

        // Summary
        EmailCampaignMetrics.MetricsSummary summary = campaignMetrics.getSummary();
        metrics.put("summary", summary);

        // Counts by status
        Map<String, Long> statusCounts = new LinkedHashMap<>();
        statusCounts.put("PENDING", emailLogRepository.countByStatus(EmailStatus.PENDING));
        statusCounts.put("QUEUED", emailLogRepository.countByStatus(EmailStatus.QUEUED));
        statusCounts.put("SENT", emailLogRepository.countByStatus(EmailStatus.SENT));
        statusCounts.put("FAILED", emailLogRepository.countByStatus(EmailStatus.FAILED));
        statusCounts.put("RETRYING", emailLogRepository.countByStatus(EmailStatus.RETRYING));
        metrics.put("statusCounts", statusCounts);

        // Latency breakdown
        Map<String, Object> latency = new LinkedHashMap<>();
        latency.put("smtp", getTimerStats("smtp.send.duration"));
        latency.put("queueWait", getTimerStats("queue.wait.duration"));
        latency.put("endToEnd", getTimerStats("email.end_to_end.duration"));
        latency.put("fanout", getTimerStats("email.fanout.duration"));
        metrics.put("latency", latency);

        return ResponseEntity.ok(ApiResponse.success(metrics));
    }

    /**
     * Get database performance metrics.
     */
    @GetMapping("/database")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getDatabaseMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>();

        metrics.put("queries", getDatabaseStats());
        metrics.put("connectionPool", getHikariStats());

        // Get query timers
        List<Map<String, Object>> queryTimers = new ArrayList<>();
        meterRegistry.find("db.query.by_name").timers().forEach(timer -> {
            Map<String, Object> timerData = new LinkedHashMap<>();
            timerData.put("query", timer.getId().getTag("query"));
            timerData.put("count", timer.count());
            timerData.put("avgMs", timer.mean(TimeUnit.MILLISECONDS));
            timerData.put("maxMs", timer.max(TimeUnit.MILLISECONDS));
            timerData.put("totalMs", timer.totalTime(TimeUnit.MILLISECONDS));
            queryTimers.add(timerData);
        });
        metrics.put("queryBreakdown", queryTimers);

        return ResponseEntity.ok(ApiResponse.success(metrics));
    }

    /**
     * Get queue performance metrics.
     */
    @GetMapping("/queue")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getQueueMetrics() {
        return ResponseEntity.ok(ApiResponse.success(getQueueStats()));
    }

    /**
     * Get throughput metrics over time.
     */
    @GetMapping("/throughput")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getThroughputMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>();

        EmailCampaignMetrics.MetricsSummary summary = campaignMetrics.getSummary();

        // Calculate various throughput metrics
        Duration uptime = Duration.between(startTime, Instant.now());
        long uptimeSeconds = uptime.getSeconds();

        metrics.put("uptimeSeconds", uptimeSeconds);
        metrics.put("totalEmailsSent", summary.getTotalSent());

        if (uptimeSeconds > 0) {
            metrics.put("avgEmailsPerSecond", (double) summary.getTotalSent() / uptimeSeconds);
            metrics.put("avgEmailsPerMinute", (double) summary.getTotalSent() / uptimeSeconds * 60);
            metrics.put("avgEmailsPerHour", (double) summary.getTotalSent() / uptimeSeconds * 3600);
        }

        // Real-time throughput from timer
        metrics.put("instantThroughput", summary.getThroughputPerSecond());

        // Fanout throughput
        metrics.put("totalFanout", summary.getTotalFanout());
        if (uptimeSeconds > 0) {
            metrics.put("fanoutPerSecond", (double) summary.getTotalFanout() / uptimeSeconds);
        }

        return ResponseEntity.ok(ApiResponse.success(metrics));
    }

    /**
     * Get latency percentiles.
     */
    @GetMapping("/latency")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getLatencyMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>();

        metrics.put("smtp", getTimerStats("smtp.send.duration"));
        metrics.put("queueWait", getTimerStats("queue.wait.duration"));
        metrics.put("endToEnd", getTimerStats("email.end_to_end.duration"));
        metrics.put("fanout", getTimerStats("email.fanout.duration"));
        metrics.put("dbQuery", getTimerStats("db.query.duration"));
        metrics.put("queueEnqueue", getTimerStats("queue.enqueue.duration"));

        return ResponseEntity.ok(ApiResponse.success(metrics));
    }

    /**
     * Get error distribution.
     */
    @GetMapping("/errors")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getErrorMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>();

        EmailCampaignMetrics.MetricsSummary summary = campaignMetrics.getSummary();

        metrics.put("totalFailed", summary.getTotalFailed());
        metrics.put("totalRetried", summary.getTotalRetried());
        metrics.put("totalPermanentFailed", summary.getTotalPermanentFailed());

        // Error breakdown by type
        Map<String, Double> errorsByType = new LinkedHashMap<>();
        meterRegistry.find("email.failed.by_type").counters().forEach(counter -> {
            errorsByType.put(counter.getId().getTag("type"), counter.count());
        });
        metrics.put("byType", errorsByType);

        // Retry attempts breakdown
        Map<String, Double> retryAttempts = new LinkedHashMap<>();
        meterRegistry.find("email.retry.by_attempt").counters().forEach(counter -> {
            retryAttempts.put("attempt_" + counter.getId().getTag("attempt"), counter.count());
        });
        metrics.put("retryAttempts", retryAttempts);

        // Permanent failure reasons
        Map<String, Double> permanentReasons = new LinkedHashMap<>();
        meterRegistry.find("email.permanent_failed.by_reason").counters().forEach(counter -> {
            permanentReasons.put(counter.getId().getTag("reason"), counter.count());
        });
        metrics.put("permanentFailureReasons", permanentReasons);

        return ResponseEntity.ok(ApiResponse.success(metrics));
    }

    /**
     * Get benchmark report - all metrics for proving system performance.
     */
    @GetMapping("/benchmark")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getBenchmarkReport() {
        Map<String, Object> report = new LinkedHashMap<>();

        // Header
        report.put("reportGeneratedAt", Instant.now().toString());
        report.put("systemUptime", Duration.between(startTime, Instant.now()).toString());

        // 1. Throughput
        Map<String, Object> throughput = new LinkedHashMap<>();
        EmailCampaignMetrics.MetricsSummary summary = campaignMetrics.getSummary();
        Duration uptime = Duration.between(startTime, Instant.now());
        long uptimeSeconds = Math.max(1, uptime.getSeconds());

        throughput.put("emailsSentPerSecond", String.format("%.2f", (double) summary.getTotalSent() / uptimeSeconds));
        throughput.put("emailsSentPerMinute", String.format("%.2f", (double) summary.getTotalSent() / uptimeSeconds * 60));
        throughput.put("peakThroughput", String.format("%.2f", summary.getThroughputPerSecond()));
        report.put("throughput", throughput);

        // 2. Latency
        Map<String, Object> latency = new LinkedHashMap<>();
        latency.put("smtp_avg_ms", String.format("%.2f", summary.getAvgSmtpLatencyMs()));
        latency.put("smtp_p95_ms", String.format("%.2f", summary.getP95SmtpLatencyMs()));
        latency.put("smtp_p99_ms", String.format("%.2f", summary.getP99SmtpLatencyMs()));
        latency.put("queue_wait_avg_ms", String.format("%.2f", summary.getAvgQueueWaitMs()));
        latency.put("queue_wait_p95_ms", String.format("%.2f", summary.getP95QueueWaitMs()));
        latency.put("end_to_end_avg_ms", String.format("%.2f", summary.getAvgEndToEndMs()));
        latency.put("end_to_end_p95_ms", String.format("%.2f", summary.getP95EndToEndMs()));
        latency.put("db_query_avg_ms", String.format("%.2f", summary.getAvgDbQueryMs()));
        report.put("latency", latency);

        // 3. Reliability
        Map<String, Object> reliability = new LinkedHashMap<>();
        reliability.put("successRate", String.format("%.2f%%", summary.getSuccessRate()));
        reliability.put("totalSent", summary.getTotalSent());
        reliability.put("totalFailed", summary.getTotalFailed());
        reliability.put("totalRetried", summary.getTotalRetried());
        reliability.put("totalPermanentFailed", summary.getTotalPermanentFailed());
        report.put("reliability", reliability);

        // 4. Resource Utilization
        Map<String, Object> resources = new LinkedHashMap<>();
        resources.put("activeWorkers", summary.getActiveWorkers());
        resources.put("currentQueueDepth", summary.getCurrentQueueDepth());
        resources.put("totalDbQueries", summary.getTotalDbQueries());

        Map<String, Object> jvm = getJvmStats();
        resources.put("heapUsedMB", jvm.get("heapUsedMB"));
        resources.put("heapMaxMB", jvm.get("heapMaxMB"));
        resources.put("threadCount", jvm.get("threadCount"));
        report.put("resources", resources);

        // 5. Database Performance
        Map<String, Object> database = new LinkedHashMap<>();
        database.put("totalQueries", summary.getTotalDbQueries());
        database.put("avgQueryTimeMs", String.format("%.2f", summary.getAvgDbQueryMs()));
        database.putAll(getHikariStats());
        report.put("database", database);

        // 6. Summary Assessment
        Map<String, Object> assessment = new LinkedHashMap<>();
        assessment.put("overallStatus", summary.getSuccessRate() > 95 ? "EXCELLENT" :
                summary.getSuccessRate() > 90 ? "GOOD" :
                        summary.getSuccessRate() > 80 ? "ACCEPTABLE" : "NEEDS_IMPROVEMENT");
        assessment.put("latencyStatus", summary.getAvgSmtpLatencyMs() < 100 ? "EXCELLENT" :
                summary.getAvgSmtpLatencyMs() < 500 ? "GOOD" :
                        summary.getAvgSmtpLatencyMs() < 1000 ? "ACCEPTABLE" : "SLOW");
        assessment.put("throughputStatus", summary.getThroughputPerSecond() > 100 ? "HIGH" :
                summary.getThroughputPerSecond() > 10 ? "MEDIUM" : "LOW");
        report.put("assessment", assessment);

        return ResponseEntity.ok(ApiResponse.success(report));
    }

    /**
     * Reset all metrics (for testing).
     */
    @PostMapping("/reset")
    public ResponseEntity<ApiResponse<String>> resetMetrics() {
        // Note: Micrometer doesn't support resetting counters directly
        // This is more for documentation purposes
        log.info("Metrics reset requested");
        return ResponseEntity.ok(ApiResponse.success("Metrics will reset on application restart"));
    }

    // ============= HELPER METHODS =============

    private Map<String, Object> getSystemInfo() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("startTime", startTime.toString());
        info.put("uptime", Duration.between(startTime, Instant.now()).toString());
        info.put("javaVersion", System.getProperty("java.version"));
        info.put("availableProcessors", Runtime.getRuntime().availableProcessors());
        return info;
    }

    private Map<String, Object> getDatabaseStats() {
        Map<String, Object> stats = new LinkedHashMap<>();

        // From our custom metrics
        EmailCampaignMetrics.MetricsSummary summary = campaignMetrics.getSummary();
        stats.put("totalQueries", summary.getTotalDbQueries());
        stats.put("avgQueryTimeMs", summary.getAvgDbQueryMs());

        // Timer stats
        stats.put("queryTimer", getTimerStats("db.query.duration"));

        return stats;
    }

    private Map<String, Object> getQueueStats() {
        Map<String, Object> stats = new LinkedHashMap<>();

        EmailCampaignMetrics.MetricsSummary summary = campaignMetrics.getSummary();
        stats.put("currentDepth", summary.getCurrentQueueDepth());
        stats.put("totalEnqueued", summary.getTotalFanout());

        // Queue timers
        stats.put("enqueueTimer", getTimerStats("queue.enqueue.duration"));
        stats.put("waitTimer", getTimerStats("queue.wait.duration"));

        // RabbitMQ metrics if available
        Search rabbitSearch = meterRegistry.find("rabbitmq");
        if (rabbitSearch.meters().iterator().hasNext()) {
            Map<String, Object> rabbit = new LinkedHashMap<>();
            var consumed = meterRegistry.find("rabbitmq.consumed").counter();
            if (consumed != null) {
                rabbit.put("consumed", consumed.count());
            }
            var published = meterRegistry.find("rabbitmq.published").counter();
            if (published != null) {
                rabbit.put("published", published.count());
            }
            stats.put("rabbitmq", rabbit);
        }

        return stats;
    }

    private Map<String, Object> getJvmStats() {
        Map<String, Object> stats = new LinkedHashMap<>();

        Runtime runtime = Runtime.getRuntime();
        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        ThreadMXBean threadBean = ManagementFactory.getThreadMXBean();

        stats.put("heapUsedMB", memoryBean.getHeapMemoryUsage().getUsed() / (1024 * 1024));
        stats.put("heapMaxMB", memoryBean.getHeapMemoryUsage().getMax() / (1024 * 1024));
        stats.put("heapCommittedMB", memoryBean.getHeapMemoryUsage().getCommitted() / (1024 * 1024));
        stats.put("nonHeapUsedMB", memoryBean.getNonHeapMemoryUsage().getUsed() / (1024 * 1024));
        stats.put("threadCount", threadBean.getThreadCount());
        stats.put("peakThreadCount", threadBean.getPeakThreadCount());
        stats.put("availableProcessors", runtime.availableProcessors());

        return stats;
    }

    private Map<String, Object> getHikariStats() {
        Map<String, Object> stats = new LinkedHashMap<>();

        // Try to get HikariCP metrics
        var activeGauge = meterRegistry.find("hikaricp.connections.active").gauge();
        if (activeGauge != null) {
            stats.put("activeConnections", (int) activeGauge.value());
        }
        var idleGauge = meterRegistry.find("hikaricp.connections.idle").gauge();
        if (idleGauge != null) {
            stats.put("idleConnections", (int) idleGauge.value());
        }
        var pendingGauge = meterRegistry.find("hikaricp.connections.pending").gauge();
        if (pendingGauge != null) {
            stats.put("pendingConnections", (int) pendingGauge.value());
        }
        var maxGauge = meterRegistry.find("hikaricp.connections.max").gauge();
        if (maxGauge != null) {
            stats.put("maxConnections", (int) maxGauge.value());
        }
        var acquireTimer = meterRegistry.find("hikaricp.connections.acquire").timer();
        if (acquireTimer != null) {
            stats.put("avgAcquireTimeMs", acquireTimer.mean(TimeUnit.MILLISECONDS));
        }

        return stats;
    }

    private Map<String, Object> getTimerStats(String timerName) {
        Map<String, Object> stats = new LinkedHashMap<>();

        Timer timer = meterRegistry.find(timerName).timer();
        if (timer != null) {
            stats.put("count", timer.count());
            stats.put("avgMs", String.format("%.2f", timer.mean(TimeUnit.MILLISECONDS)));
            stats.put("maxMs", String.format("%.2f", timer.max(TimeUnit.MILLISECONDS)));
            stats.put("totalMs", String.format("%.2f", timer.totalTime(TimeUnit.MILLISECONDS)));

            // Percentiles
            var snapshot = timer.takeSnapshot();
            if (snapshot.percentileValues().length > 0) {
                Map<String, String> percentiles = new LinkedHashMap<>();
                for (var pv : snapshot.percentileValues()) {
                    percentiles.put("p" + (int)(pv.percentile() * 100),
                            String.format("%.2f", pv.value(TimeUnit.MILLISECONDS)));
                }
                stats.put("percentiles", percentiles);
            }
        }

        return stats;
    }
}
