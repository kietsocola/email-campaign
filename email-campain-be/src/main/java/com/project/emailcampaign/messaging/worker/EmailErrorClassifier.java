package com.project.emailcampaign.messaging.worker;

import com.project.emailcampaign.email.provider.FakeSmtpEmailProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Classifies email sending errors to determine appropriate retry strategy.
 *
 * Error types:
 * - TRANSIENT: Temporary errors that should be retried with backoff (connection timeout, 503, etc.)
 * - RATE_LIMITED: Rate limit errors that need longer delays (429, 421, etc.)
 * - PERMANENT: Permanent errors that should NOT be retried (invalid email, 550, etc.)
 * - UNKNOWN: Unrecognized errors, treated as transient
 */
@Slf4j
@Component
public class EmailErrorClassifier {

    public enum ErrorType {
        TRANSIENT,      // Retry with normal backoff
        RATE_LIMITED,   // Retry with longer delay
        PERMANENT,      // Do NOT retry, send to DLQ immediately
        UNKNOWN         // Treat as transient
    }

    /**
     * Classify an exception to determine retry strategy.
     */
    public ErrorType classify(Exception e) {
        // Check for custom exception types first
        if (e instanceof FakeSmtpEmailProvider.PermanentEmailException) {
            return ErrorType.PERMANENT;
        }
        if (e instanceof FakeSmtpEmailProvider.RateLimitException) {
            return ErrorType.RATE_LIMITED;
        }
        if (e instanceof FakeSmtpEmailProvider.TransientEmailException) {
            return ErrorType.TRANSIENT;
        }

        // Classify by message content
        String message = e.getMessage();
        if (message == null) {
            return ErrorType.UNKNOWN;
        }

        String lowerMessage = message.toLowerCase();

        // Permanent errors - DO NOT RETRY
        if (isPermanentError(lowerMessage)) {
            log.debug("Classified as PERMANENT error: {}", message);
            return ErrorType.PERMANENT;
        }

        // Rate limit errors - RETRY with longer delay
        if (isRateLimitError(lowerMessage)) {
            log.debug("Classified as RATE_LIMITED error: {}", message);
            return ErrorType.RATE_LIMITED;
        }

        // Transient errors - RETRY with normal backoff
        if (isTransientError(lowerMessage)) {
            log.debug("Classified as TRANSIENT error: {}", message);
            return ErrorType.TRANSIENT;
        }

        log.debug("Classified as UNKNOWN error: {}", message);
        return ErrorType.UNKNOWN;
    }

    /**
     * Check if error is permanent (should not retry).
     */
    private boolean isPermanentError(String message) {
        return message.contains("550") ||                    // User not found
               message.contains("551") ||                    // User not local
               message.contains("552") ||                    // Exceeded storage
               message.contains("553") ||                    // Mailbox name invalid
               message.contains("554") ||                    // Transaction failed
               message.contains("invalid email") ||
               message.contains("invalid address") ||
               message.contains("user not found") ||
               message.contains("user unknown") ||
               message.contains("mailbox not found") ||
               message.contains("mailbox unavailable") ||
               message.contains("no such user") ||
               message.contains("recipient rejected") ||
               message.contains("address rejected") ||
               message.contains("spam") ||
               message.contains("blocked") ||
               message.contains("blacklist") ||
               message.contains("banned") ||
               message.contains("unsubscribed") ||
               message.contains("does not exist");
    }

    /**
     * Check if error is rate-limited.
     */
    private boolean isRateLimitError(String message) {
        return message.contains("429") ||                    // Too Many Requests
               message.contains("421") ||                    // Too many connections
               message.contains("452") ||                    // Too many recipients
               message.contains("too many") ||
               message.contains("rate limit") ||
               message.contains("throttle") ||
               message.contains("quota exceeded") ||
               message.contains("sending limit") ||
               message.contains("daily limit") ||
               message.contains("hourly limit");
    }

    /**
     * Check if error is transient (temporary, should retry).
     */
    private boolean isTransientError(String message) {
        return message.contains("timeout") ||
               message.contains("timed out") ||
               message.contains("connection") ||
               message.contains("network") ||
               message.contains("socket") ||
               message.contains("503") ||                    // Service unavailable
               message.contains("502") ||                    // Bad gateway
               message.contains("504") ||                    // Gateway timeout
               message.contains("temporarily") ||
               message.contains("try again") ||
               message.contains("retry") ||
               message.contains("unavailable") ||
               message.contains("busy") ||
               message.contains("overload");
    }

    /**
     * Get human-readable description for error type.
     */
    public String getErrorTypeDescription(ErrorType errorType) {
        switch (errorType) {
            case PERMANENT:
                return "Permanent error - will not retry";
            case RATE_LIMITED:
                return "Rate limited - will retry with longer delay";
            case TRANSIENT:
                return "Transient error - will retry with backoff";
            case UNKNOWN:
            default:
                return "Unknown error - will retry with default backoff";
        }
    }
}
