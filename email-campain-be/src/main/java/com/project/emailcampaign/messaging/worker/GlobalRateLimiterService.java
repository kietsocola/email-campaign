package com.project.emailcampaign.messaging.worker;

import com.google.common.util.concurrent.RateLimiter;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Global rate limiter to protect SMTP infrastructure.
 *
 * This ensures the total email sending rate across all campaigns
 * does not exceed the SMTP provider's limits.
 *
 * Unlike per-campaign rate limiting, this is a GLOBAL limit
 * that applies to the entire system.
 *
 * Example:
 * - SMTP limit: 500 emails/minute
 * - 10 campaigns running, each with 100/minute limit
 * - Without global limit: 10 * 100 = 1000/minute (exceeds SMTP!)
 * - With global limit: Total capped at 500/minute
 */
@Slf4j
@Service
public class GlobalRateLimiterService {

    @Value("${app.email.global-rate-limit-per-minute:500}")
    private int globalRateLimitPerMinute;

    @Value("${app.email.global-rate-limit-enabled:true}")
    private boolean enabled;

    private RateLimiter rateLimiter;
    private final AtomicLong acquiredCount = new AtomicLong(0);
    private final AtomicLong waitedCount = new AtomicLong(0);

    @PostConstruct
    public void init() {
        // Convert emails per minute to permits per second
        double permitsPerSecond = globalRateLimitPerMinute / 60.0;
        this.rateLimiter = RateLimiter.create(permitsPerSecond);

        log.info("Global rate limiter initialized: {} emails/minute ({} permits/second)",
            globalRateLimitPerMinute, permitsPerSecond);
    }

    /**
     * Acquire permit (blocks until available).
     * Use this before sending each email.
     */
    public void acquire() {
        if (!enabled) {
            return;
        }

        double waitTime = rateLimiter.acquire();
        acquiredCount.incrementAndGet();

        if (waitTime > 0.01) { // More than 10ms wait
            waitedCount.incrementAndGet();
            log.debug("Global rate limiter: waited {}ms for permit", (long)(waitTime * 1000));
        }
    }

    /**
     * Try to acquire permit without blocking.
     * Returns true if permit acquired, false if rate limit exceeded.
     */
    public boolean tryAcquire() {
        if (!enabled) {
            return true;
        }

        boolean acquired = rateLimiter.tryAcquire();
        if (acquired) {
            acquiredCount.incrementAndGet();
        }
        return acquired;
    }

    /**
     * Get current rate (permits per second).
     */
    public double getCurrentRate() {
        return rateLimiter.getRate();
    }

    /**
     * Update rate limit dynamically.
     */
    public void setRatePerMinute(int emailsPerMinute) {
        double permitsPerSecond = emailsPerMinute / 60.0;
        rateLimiter.setRate(permitsPerSecond);
        this.globalRateLimitPerMinute = emailsPerMinute;

        log.info("Global rate limit updated to {} emails/minute", emailsPerMinute);
    }

    /**
     * Check if global rate limiting is enabled.
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Enable/disable global rate limiting.
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        log.info("Global rate limiter {}", enabled ? "enabled" : "disabled");
    }

    // Metrics getters
    public long getAcquiredCount() {
        return acquiredCount.get();
    }

    public long getWaitedCount() {
        return waitedCount.get();
    }

    public void resetMetrics() {
        acquiredCount.set(0);
        waitedCount.set(0);
    }
}
