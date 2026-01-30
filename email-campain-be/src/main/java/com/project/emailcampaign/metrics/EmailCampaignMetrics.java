package com.project.emailcampaign.metrics;

import io.micrometer.core.instrument.*;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * Comprehensive metrics for Email Campaign System.
 *
 * Metrics categories:
 * 1. FANOUT - Campaign fanout to queue
 * 2. QUEUE - Queue operations
 * 3. SMTP - Email sending
 * 4. DATABASE - Query performance
 * 5. END_TO_END - Total processing time
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailCampaignMetrics {

    private final MeterRegistry meterRegistry;

    // ============= COUNTERS =============
    private Counter emailsSentCounter;
    private Counter emailsFailedCounter;
    private Counter emailsRetriedCounter;
    private Counter emailsPermanentFailedCounter;
    private Counter fanoutEmailsCounter;
    private Counter queueEnqueueCounter;
    private Counter queueDequeueCounter;
    private Counter dbQueriesCounter;

    // ============= TIMERS =============
    private Timer fanoutTimer;           // Time to fanout a campaign
    private Timer queueEnqueueTimer;     // Time to enqueue a message
    private Timer queueWaitTimer;        // Time message waits in queue
    private Timer smtpSendTimer;         // Time to send via SMTP
    private Timer dbQueryTimer;          // Database query time
    private Timer endToEndTimer;         // Total time from enqueue to sent

    // ============= GAUGES =============
    private final AtomicLong queueDepth = new AtomicLong(0);
    private final AtomicLong activeWorkers = new AtomicLong(0);
    private final AtomicLong pendingEmails = new AtomicLong(0);

    // ============= DISTRIBUTION SUMMARIES =============
    private DistributionSummary batchSizeSummary;

    // Track enqueue times for calculating queue wait time
    private final ConcurrentHashMap<Long, Long> enqueueTimestamps = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        // Initialize counters
        emailsSentCounter = Counter.builder("email.sent.total")
                .description("Total emails sent successfully")
                .register(meterRegistry);

        emailsFailedCounter = Counter.builder("email.failed.total")
                .description("Total emails failed")
                .register(meterRegistry);

        emailsRetriedCounter = Counter.builder("email.retried.total")
                .description("Total emails retried")
                .register(meterRegistry);

        emailsPermanentFailedCounter = Counter.builder("email.permanent_failed.total")
                .description("Total emails permanently failed")
                .register(meterRegistry);

        fanoutEmailsCounter = Counter.builder("email.fanout.total")
                .description("Total emails pushed to queue by fanout")
                .register(meterRegistry);

        queueEnqueueCounter = Counter.builder("queue.enqueue.total")
                .description("Total messages enqueued")
                .register(meterRegistry);

        queueDequeueCounter = Counter.builder("queue.dequeue.total")
                .description("Total messages dequeued")
                .register(meterRegistry);

        dbQueriesCounter = Counter.builder("db.queries.total")
                .description("Total database queries")
                .register(meterRegistry);

        // Initialize timers
        fanoutTimer = Timer.builder("email.fanout.duration")
                .description("Time to fanout a campaign to queue")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry);

        queueEnqueueTimer = Timer.builder("queue.enqueue.duration")
                .description("Time to enqueue a message")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry);

        queueWaitTimer = Timer.builder("queue.wait.duration")
                .description("Time message waits in queue before processing")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry);

        smtpSendTimer = Timer.builder("smtp.send.duration")
                .description("Time to send email via SMTP")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry);

        dbQueryTimer = Timer.builder("db.query.duration")
                .description("Database query execution time")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry);

        endToEndTimer = Timer.builder("email.end_to_end.duration")
                .description("Total time from enqueue to sent")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry);

        // Initialize gauges
        Gauge.builder("queue.depth", queueDepth, AtomicLong::get)
                .description("Current queue depth")
                .register(meterRegistry);

        Gauge.builder("workers.active", activeWorkers, AtomicLong::get)
                .description("Number of active workers")
                .register(meterRegistry);

        Gauge.builder("email.pending", pendingEmails, AtomicLong::get)
                .description("Number of pending emails")
                .register(meterRegistry);

        // Initialize distribution summaries
        batchSizeSummary = DistributionSummary.builder("email.batch.size")
                .description("Batch sizes during fanout")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry);

        log.info("Email campaign metrics initialized");
    }

    // ============= FANOUT METRICS =============

    public void recordFanoutStart(Long campaignId) {
        log.debug("Fanout started for campaign {}", campaignId);
    }

    public void recordFanoutComplete(Long campaignId, int totalEmails, long durationMs) {
        fanoutTimer.record(durationMs, TimeUnit.MILLISECONDS);
        fanoutEmailsCounter.increment(totalEmails);
        log.debug("Fanout completed for campaign {}: {} emails in {}ms", campaignId, totalEmails, durationMs);
    }

    public void recordBatchSize(int size) {
        batchSizeSummary.record(size);
    }

    // ============= QUEUE METRICS =============

    public void recordEnqueue(Long emailLogId) {
        queueEnqueueCounter.increment();
        queueDepth.incrementAndGet();
        enqueueTimestamps.put(emailLogId, System.currentTimeMillis());
    }

    public void recordEnqueueWithDuration(long durationNanos) {
        queueEnqueueTimer.record(durationNanos, TimeUnit.NANOSECONDS);
        queueEnqueueCounter.increment();
        queueDepth.incrementAndGet();
    }

    public void recordDequeue(Long emailLogId) {
        queueDequeueCounter.increment();
        queueDepth.decrementAndGet();

        // Calculate queue wait time
        Long enqueueTime = enqueueTimestamps.remove(emailLogId);
        if (enqueueTime != null) {
            long waitMs = System.currentTimeMillis() - enqueueTime;
            queueWaitTimer.record(waitMs, TimeUnit.MILLISECONDS);
        }
    }

    public void setQueueDepth(long depth) {
        queueDepth.set(depth);
    }

    // ============= SMTP METRICS =============

    public void recordSmtpSend(long durationMs, boolean success) {
        smtpSendTimer.record(durationMs, TimeUnit.MILLISECONDS);
        if (success) {
            emailsSentCounter.increment();
        } else {
            emailsFailedCounter.increment();
        }
    }

    public void recordSmtpSuccess(long durationMs) {
        smtpSendTimer.record(durationMs, TimeUnit.MILLISECONDS);
        emailsSentCounter.increment();
    }

    public void recordSmtpFailure(String errorType) {
        emailsFailedCounter.increment();
        Counter.builder("email.failed.by_type")
                .tag("type", errorType)
                .register(meterRegistry)
                .increment();
    }

    public void recordRetry(int attemptNumber) {
        emailsRetriedCounter.increment();
        Counter.builder("email.retry.by_attempt")
                .tag("attempt", String.valueOf(attemptNumber))
                .register(meterRegistry)
                .increment();
    }

    public void recordPermanentFailure(String reason) {
        emailsPermanentFailedCounter.increment();
        Counter.builder("email.permanent_failed.by_reason")
                .tag("reason", reason)
                .register(meterRegistry)
                .increment();
    }

    // ============= DATABASE METRICS =============

    public void recordDbQuery(String queryName, long durationMs) {
        dbQueryTimer.record(durationMs, TimeUnit.MILLISECONDS);
        dbQueriesCounter.increment();
        Timer.builder("db.query.by_name")
                .tag("query", queryName)
                .register(meterRegistry)
                .record(durationMs, TimeUnit.MILLISECONDS);
    }

    public <T> T timeDbQuery(String queryName, Supplier<T> query) {
        long start = System.currentTimeMillis();
        try {
            return query.get();
        } finally {
            recordDbQuery(queryName, System.currentTimeMillis() - start);
        }
    }

    // ============= END-TO-END METRICS =============

    public void recordEndToEnd(Long emailLogId, long totalDurationMs) {
        endToEndTimer.record(totalDurationMs, TimeUnit.MILLISECONDS);
    }

    // ============= WORKER METRICS =============

    public void workerStarted() {
        activeWorkers.incrementAndGet();
    }

    public void workerStopped() {
        activeWorkers.decrementAndGet();
    }

    public void setPendingEmails(long count) {
        pendingEmails.set(count);
    }

    // ============= CAMPAIGN-SPECIFIC METRICS =============

    public void recordCampaignMetric(Long campaignId, String metricName, double value) {
        Gauge.builder("campaign." + metricName, () -> value)
                .tag("campaign_id", String.valueOf(campaignId))
                .register(meterRegistry);
    }

    // ============= SUMMARY GETTERS =============

    public MetricsSummary getSummary() {
        return MetricsSummary.builder()
                .totalSent((long) emailsSentCounter.count())
                .totalFailed((long) emailsFailedCounter.count())
                .totalRetried((long) emailsRetriedCounter.count())
                .totalPermanentFailed((long) emailsPermanentFailedCounter.count())
                .totalFanout((long) fanoutEmailsCounter.count())
                .currentQueueDepth(queueDepth.get())
                .activeWorkers(activeWorkers.get())
                .avgSmtpLatencyMs(getTimerMean(smtpSendTimer))
                .p95SmtpLatencyMs(getTimerPercentile(smtpSendTimer, 0.95))
                .p99SmtpLatencyMs(getTimerPercentile(smtpSendTimer, 0.99))
                .avgQueueWaitMs(getTimerMean(queueWaitTimer))
                .p95QueueWaitMs(getTimerPercentile(queueWaitTimer, 0.95))
                .avgEndToEndMs(getTimerMean(endToEndTimer))
                .p95EndToEndMs(getTimerPercentile(endToEndTimer, 0.95))
                .avgDbQueryMs(getTimerMean(dbQueryTimer))
                .totalDbQueries((long) dbQueriesCounter.count())
                .throughputPerSecond(calculateThroughput())
                .successRate(calculateSuccessRate())
                .build();
    }

    private double getTimerMean(Timer timer) {
        return timer.mean(TimeUnit.MILLISECONDS);
    }

    private double getTimerPercentile(Timer timer, double percentile) {
        // Micrometer doesn't directly expose percentiles, use snapshot
        return timer.takeSnapshot().percentileValues().length > 0
                ? timer.takeSnapshot().percentileValues()[0].value(TimeUnit.MILLISECONDS)
                : 0.0;
    }

    private double calculateThroughput() {
        // Emails sent per second (approximate)
        double totalSeconds = smtpSendTimer.totalTime(TimeUnit.SECONDS);
        if (totalSeconds > 0) {
            return emailsSentCounter.count() / totalSeconds;
        }
        return 0.0;
    }

    private double calculateSuccessRate() {
        double total = emailsSentCounter.count() + emailsFailedCounter.count() + emailsPermanentFailedCounter.count();
        if (total > 0) {
            return (emailsSentCounter.count() / total) * 100.0;
        }
        return 100.0;
    }

    // ============= SUMMARY DTO =============

    @lombok.Builder
    @lombok.Data
    public static class MetricsSummary {
        private long totalSent;
        private long totalFailed;
        private long totalRetried;
        private long totalPermanentFailed;
        private long totalFanout;
        private long currentQueueDepth;
        private long activeWorkers;

        // Latencies
        private double avgSmtpLatencyMs;
        private double p95SmtpLatencyMs;
        private double p99SmtpLatencyMs;
        private double avgQueueWaitMs;
        private double p95QueueWaitMs;
        private double avgEndToEndMs;
        private double p95EndToEndMs;
        private double avgDbQueryMs;
        private long totalDbQueries;

        // Rates
        private double throughputPerSecond;
        private double successRate;
    }
}
