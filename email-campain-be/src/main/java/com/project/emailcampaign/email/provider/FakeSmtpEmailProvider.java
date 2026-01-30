package com.project.emailcampaign.email.provider;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Fake SMTP Provider for testing purposes.
 * Simulates email sending without actually sending emails.
 * Can be configured to simulate various error scenarios.
 */
@Slf4j
@Component
public class FakeSmtpEmailProvider implements EmailProvider {

    @Value("${app.email.fake.enabled:true}")
    private boolean enabled;

    @Value("${app.email.fake.delay-ms:100}")
    private int delayMs;

    @Value("${app.email.fake.failure-rate:0.0}")
    private double failureRate;

    @Value("${app.email.fake.rate-limit-failure-rate:0.0}")
    private double rateLimitFailureRate;

    @Value("${app.email.fake.permanent-failure-rate:0.0}")
    private double permanentFailureRate;

    private final Random random = new Random();
    private final AtomicLong sentCount = new AtomicLong(0);
    private final AtomicLong failedCount = new AtomicLong(0);
    private final ConcurrentHashMap<String, EmailMessage> sentEmails = new ConcurrentHashMap<>();

    @Override
    public String send(EmailMessage message) throws Exception {
        if (!enabled) {
            throw new Exception("Fake SMTP Provider is disabled");
        }

        // Simulate network delay
        if (delayMs > 0) {
            Thread.sleep(delayMs + random.nextInt(50));
        }

        // Simulate permanent failure (invalid email, etc.)
        if (random.nextDouble() < permanentFailureRate) {
            failedCount.incrementAndGet();
            log.warn("[FAKE SMTP] Simulated PERMANENT failure for: {}", message.getTo());
            throw new PermanentEmailException("550 User not found: " + message.getTo());
        }

        // Simulate rate limit failure
        if (random.nextDouble() < rateLimitFailureRate) {
            failedCount.incrementAndGet();
            log.warn("[FAKE SMTP] Simulated RATE LIMIT failure for: {}", message.getTo());
            throw new RateLimitException("429 Too Many Requests - Rate limit exceeded");
        }

        // Simulate transient failure (connection timeout, etc.)
        if (random.nextDouble() < failureRate) {
            failedCount.incrementAndGet();
            log.warn("[FAKE SMTP] Simulated TRANSIENT failure for: {}", message.getTo());
            throw new TransientEmailException("Connection timeout - please retry");
        }

        // Success - generate message ID
        String messageId = "fake-" + UUID.randomUUID().toString();
        sentCount.incrementAndGet();

        // Store sent email for testing/verification
        sentEmails.put(messageId, message);

        log.info("[FAKE SMTP] Email sent successfully to: {} (messageId: {})",
            message.getTo(), messageId);

        return messageId;
    }

    @Override
    public String getProviderName() {
        return "FAKE";
    }

    @Override
    public boolean isHealthy() {
        return enabled;
    }

    @Override
    public int getRateLimitPerMinute() {
        return 10000; // High limit for testing
    }

    // Helper methods for testing
    public long getSentCount() {
        return sentCount.get();
    }

    public long getFailedCount() {
        return failedCount.get();
    }

    public EmailMessage getSentEmail(String messageId) {
        return sentEmails.get(messageId);
    }

    public void clearStats() {
        sentCount.set(0);
        failedCount.set(0);
        sentEmails.clear();
    }

    // Custom exceptions for error classification
    public static class TransientEmailException extends Exception {
        public TransientEmailException(String message) {
            super(message);
        }
    }

    public static class PermanentEmailException extends Exception {
        public PermanentEmailException(String message) {
            super(message);
        }
    }

    public static class RateLimitException extends Exception {
        public RateLimitException(String message) {
            super(message);
        }
    }
}
