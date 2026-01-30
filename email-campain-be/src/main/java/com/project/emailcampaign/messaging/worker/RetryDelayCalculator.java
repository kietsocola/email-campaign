package com.project.emailcampaign.messaging.worker;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Random;

/**
 * Calculates retry delay with exponential backoff and jitter.
 *
 * This prevents "retry storm" by:
 * 1. Exponential backoff: Each retry waits longer (1min, 2min, 4min, 8min...)
 * 2. Jitter: Random variation (+/- 30%) to spread out retries
 *
 * Example with base delay 60s:
 * - Retry 1: 60s * 2^1 = 120s +/- 36s = 84-156s
 * - Retry 2: 60s * 2^2 = 240s +/- 72s = 168-312s
 * - Retry 3: 60s * 2^3 = 480s +/- 144s = 336-624s
 */
@Slf4j
@Component
public class RetryDelayCalculator {

    @Value("${app.email.retry.base-delay-ms:60000}")
    private long baseDelayMs;

    @Value("${app.email.retry.jitter-factor:0.3}")
    private double jitterFactor;

    @Value("${app.email.retry.max-delay-ms:3600000}")
    private long maxDelayMs;

    @Value("${app.email.retry.multiplier:2.0}")
    private double multiplier;

    private final Random random = new Random();

    /**
     * Calculate delay for retry attempt with exponential backoff + jitter.
     *
     * @param retryCount Current retry count (1-based)
     * @return Delay in milliseconds
     */
    public long calculateDelay(int retryCount) {
        // Exponential backoff: baseDelay * multiplier^retryCount
        long exponentialDelay = (long) (baseDelayMs * Math.pow(multiplier, retryCount));

        // Cap at max delay
        exponentialDelay = Math.min(exponentialDelay, maxDelayMs);

        // Add jitter (+/- jitterFactor)
        // e.g., with jitterFactor=0.3, delay could be 70%-130% of exponentialDelay
        double jitter = (random.nextDouble() * 2 - 1) * jitterFactor;
        long jitteredDelay = (long) (exponentialDelay * (1 + jitter));

        // Ensure minimum delay
        jitteredDelay = Math.max(jitteredDelay, baseDelayMs / 2);

        log.debug("Calculated retry delay for attempt {}: {}ms (base: {}ms, exponential: {}ms)",
            retryCount, jitteredDelay, baseDelayMs, exponentialDelay);

        return jitteredDelay;
    }

    /**
     * Calculate delay for rate-limited errors (longer delay).
     *
     * @param retryCount Current retry count
     * @return Delay in milliseconds (2x normal delay)
     */
    public long calculateRateLimitDelay(int retryCount) {
        return calculateDelay(retryCount) * 2;
    }

    /**
     * Get minimum delay (for immediate retries that still need some spacing).
     */
    public long getMinimumDelay() {
        return baseDelayMs / 2;
    }

    /**
     * Get base delay configuration.
     */
    public long getBaseDelayMs() {
        return baseDelayMs;
    }
}
