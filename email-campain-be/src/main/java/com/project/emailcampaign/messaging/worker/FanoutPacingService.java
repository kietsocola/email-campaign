package com.project.emailcampaign.messaging.worker;

import com.google.common.util.concurrent.RateLimiter;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Pacing service for fanout operations.
 *
 * This prevents "queue spike" by controlling the rate at which
 * emails are pushed from fanout to the send queue.
 *
 * Without pacing:
 * - Campaign with 500k emails
 * - Fanout pushes 500k messages to queue in seconds
 * - Queue depth spikes, workers scale up suddenly
 * - SMTP/Redis get overwhelmed
 *
 * With pacing:
 * - Fanout pushes at controlled rate (e.g., 1000/second)
 * - Queue depth stays manageable
 * - Workers scale up gradually
 * - System remains stable
 */
@Slf4j
@Service
public class FanoutPacingService {

    @Value("${app.fanout.rate-per-second:1000}")
    private int ratePerSecond;

    @Value("${app.fanout.pacing-enabled:true}")
    private boolean enabled;

    @Value("${app.fanout.burst-size:100}")
    private int burstSize;

    private RateLimiter rateLimiter;
    private final AtomicLong totalQueued = new AtomicLong(0);
    private final AtomicLong totalBatches = new AtomicLong(0);

    @PostConstruct
    public void init() {
        this.rateLimiter = RateLimiter.create(ratePerSecond);

        log.info("Fanout pacing initialized: {} messages/second, burst size: {}",
            ratePerSecond, burstSize);
    }

    /**
     * Acquire permit for a single message.
     * Blocks until permit is available.
     */
    public void acquire() {
        if (!enabled) {
            return;
        }

        rateLimiter.acquire();
        totalQueued.incrementAndGet();
    }

    /**
     * Acquire permits for a batch of messages.
     * Use this before pushing a batch to the queue.
     *
     * @param batchSize Number of messages in the batch
     */
    public void acquireBatch(int batchSize) {
        if (!enabled) {
            return;
        }

        // Acquire permits for the entire batch
        rateLimiter.acquire(batchSize);
        totalQueued.addAndGet(batchSize);
        totalBatches.incrementAndGet();

        log.debug("Fanout pacing: acquired permits for batch of {} messages", batchSize);
    }

    /**
     * Try to acquire permit without blocking.
     */
    public boolean tryAcquire() {
        if (!enabled) {
            return true;
        }

        boolean acquired = rateLimiter.tryAcquire();
        if (acquired) {
            totalQueued.incrementAndGet();
        }
        return acquired;
    }

    /**
     * Try to acquire batch permits without blocking.
     */
    public boolean tryAcquireBatch(int batchSize) {
        if (!enabled) {
            return true;
        }

        boolean acquired = rateLimiter.tryAcquire(batchSize);
        if (acquired) {
            totalQueued.addAndGet(batchSize);
            totalBatches.incrementAndGet();
        }
        return acquired;
    }

    /**
     * Get current rate configuration.
     */
    public int getRatePerSecond() {
        return ratePerSecond;
    }

    /**
     * Update rate dynamically.
     */
    public void setRatePerSecond(int newRate) {
        this.ratePerSecond = newRate;
        this.rateLimiter.setRate(newRate);
        log.info("Fanout pacing rate updated to {} messages/second", newRate);
    }

    /**
     * Check if pacing is enabled.
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Enable/disable pacing.
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        log.info("Fanout pacing {}", enabled ? "enabled" : "disabled");
    }

    /**
     * Get burst size configuration.
     */
    public int getBurstSize() {
        return burstSize;
    }

    // Metrics
    public long getTotalQueued() {
        return totalQueued.get();
    }

    public long getTotalBatches() {
        return totalBatches.get();
    }

    public void resetMetrics() {
        totalQueued.set(0);
        totalBatches.set(0);
    }
}
