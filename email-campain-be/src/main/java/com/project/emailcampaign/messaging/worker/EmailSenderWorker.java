package com.project.emailcampaign.messaging.worker;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.project.emailcampaign.email.provider.EmailMessage;
import com.project.emailcampaign.email.provider.EmailProvider;
import com.project.emailcampaign.email.provider.FakeSmtpEmailProvider;
import com.project.emailcampaign.email.provider.EmailProviderFactory;
import com.project.emailcampaign.entity.EmailLog;
import com.project.emailcampaign.enums.EmailStatus;
import com.project.emailcampaign.messaging.queue.EmailQueueMessage;
import com.project.emailcampaign.metrics.EmailCampaignMetrics;
import com.project.emailcampaign.repository.EmailLogRepository;
import com.project.emailcampaign.service.CampaignStatsService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Email Sender Worker with improvements:
 *
 * 1. Separated queues: New emails (7 workers) vs Retry emails (3 workers)
 * 2. Global rate limiting: Protects SMTP infrastructure
 * 3. Error classification: PERMANENT vs TRANSIENT vs RATE_LIMITED
 * 4. Exponential backoff + jitter: Prevents retry storm
 * 5. Metrics tracking: Observability
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EmailSenderWorker {

    private final EmailProviderFactory emailProviderFactory;
    private final EmailLogRepository emailLogRepository;
    private final CampaignStatsService campaignStatsService;
    private final RabbitTemplate rabbitTemplate;
    private final RateLimiterService rateLimiterService;
    private final GlobalRateLimiterService globalRateLimiterService;
    private final RetryDelayCalculator retryDelayCalculator;
    private final EmailErrorClassifier errorClassifier;
    private final EmailMetricsService metricsService;
    private final EmailCampaignMetrics campaignMetrics;
    private final FakeSmtpEmailProvider fakeSmtpEmailProvider; // Inject thay vì new

    @Value("${rabbitmq.exchanges.email}")
    private String emailExchange;

    @Value("${app.email.sender.from-address:noreply@example.com}")
    private String fromAddress;

    /**
     * Worker for NEW emails (from fanout).
     * Higher concurrency (7 workers) for better throughput.
     */
    @RabbitListener(
        queues = "${rabbitmq.queues.email-send-new:email.send.new}",
        concurrency = "5-7"
    )
    public void sendNewEmail(EmailQueueMessage emailQueueMessage) {
        log.debug("Processing NEW email for: {}", emailQueueMessage.getRecipientEmail());
        processEmail(emailQueueMessage, false);
    }

    /**
     * Worker for RETRY emails.
     * Lower concurrency (3 workers) to avoid overwhelming system during recovery.
     */
    @RabbitListener(
        queues = "${rabbitmq.queues.email-send-retry:email.send.retry}",
        concurrency = "2-3"
    )
    public void sendRetryEmail(EmailQueueMessage emailQueueMessage) {
        log.debug("Processing RETRY email for: {} (attempt {})",
            emailQueueMessage.getRecipientEmail(),
            emailQueueMessage.getRetryCount());
        processEmail(emailQueueMessage, true);
    }

    /**
     * Core email processing logic.
     */
    private void processEmail(EmailQueueMessage emailQueueMessage, boolean isRetry) {
        long startTime = System.currentTimeMillis();
        long smtpStartTime = 0;

        // Track dequeue from queue
        campaignMetrics.recordDequeue(emailQueueMessage.getEmailLogId());

        // Get email provider - use injected FakeSmtpEmailProvider for testing
        // For production: EmailProvider emailProvider = emailProviderFactory.getProviderWithFailover();
        EmailProvider emailProvider = fakeSmtpEmailProvider;

        // Load email log from database
        long dbStart = System.currentTimeMillis();
        EmailLog emailLog = emailLogRepository.findById(emailQueueMessage.getEmailLogId())
            .orElse(null);
        campaignMetrics.recordDbQuery("findEmailLogById", System.currentTimeMillis() - dbStart);

        if (emailLog == null) {
            log.warn("EmailLog not found: {}", emailQueueMessage.getEmailLogId());
            return;
        }

        // Check if email is in sendable state (PENDING, QUEUED, or RETRYING)
        if (emailLog.getStatus() != EmailStatus.PENDING &&
            emailLog.getStatus() != EmailStatus.QUEUED &&
            emailLog.getStatus() != EmailStatus.RETRYING) {
            log.warn("EmailLog {} is not in a sendable state: {}",
                emailLog.getId(), emailLog.getStatus());
            return;
        }

        try {
            // Apply Global rate limiting (protects SMTP)
            globalRateLimiterService.acquire();

            // Apply Campaign-specific rate limiting
            rateLimiterService.acquire(emailQueueMessage.getCampaignId());

            // Build email message
            EmailMessage emailMessage = EmailMessage.builder()
                .to(emailQueueMessage.getRecipientEmail())
                .from(fromAddress)
                .subject(emailQueueMessage.getSubject())
                .htmlBody(emailQueueMessage.getHtmlBody())
                .build();

            // Send email - track SMTP time
            smtpStartTime = System.currentTimeMillis();
            String messageId = emailProvider.send(emailMessage);
            long smtpLatencyMs = System.currentTimeMillis() - smtpStartTime;

            // Calculate total latency
            long totalLatencyMs = System.currentTimeMillis() - startTime;

            // Mark as sent
            emailLog.markAsSent(messageId);
            emailLog.setProviderName(emailProvider.getProviderName());
            emailLogRepository.save(emailLog);

            // Update campaign counts (atomic, thread-safe)
            campaignStatsService.incrementSentCount(emailQueueMessage.getCampaignId());

            // Record metrics
            metricsService.recordSent(emailQueueMessage.getCampaignId(), smtpLatencyMs);
            campaignMetrics.recordSmtpSuccess(smtpLatencyMs);
            campaignMetrics.recordEndToEnd(emailQueueMessage.getEmailLogId(), totalLatencyMs);

            log.info("Email sent successfully to: {} (smtp: {}ms, total: {}ms)",
                emailQueueMessage.getRecipientEmail(), smtpLatencyMs, totalLatencyMs);

        } catch (Exception e) {
            // Record SMTP failure metrics
            long smtpDuration = smtpStartTime > 0 ? System.currentTimeMillis() - smtpStartTime : 0;
            campaignMetrics.recordSmtpSend(smtpDuration, false);

            handleSendError(emailQueueMessage, emailLog, e, isRetry);
        }
    }

    /**
     * Handle send errors with error classification and appropriate retry strategy.
     */
    private void handleSendError(EmailQueueMessage msg, EmailLog emailLog, Exception e, boolean isRetry) {
        log.error("Failed to send email to {}: {}",
            msg.getRecipientEmail(), e.getMessage());

        // Classify error
        EmailErrorClassifier.ErrorType errorType = errorClassifier.classify(e);

        switch (errorType) {
            case PERMANENT:
                handlePermanentError(msg, emailLog, e);
                break;

            case RATE_LIMITED:
                handleRateLimitedError(msg, emailLog, e);
                break;

            case TRANSIENT:
            case UNKNOWN:
            default:
                handleTransientError(msg, emailLog, e);
                break;
        }
    }

    /**
     * Handle permanent errors (invalid email, blocked, etc.)
     * Do NOT retry - send directly to DLQ.
     */
    private void handlePermanentError(EmailQueueMessage msg, EmailLog emailLog, Exception e) {
        log.warn("PERMANENT error for {}: {} - sending to DLQ",
            msg.getRecipientEmail(), e.getMessage());

        // Mark as failed
        emailLog.markAsFailed(e.getMessage(), "PERMANENT");
        emailLogRepository.save(emailLog);

        // Update campaign counts (atomic, thread-safe)
        campaignStatsService.incrementFailedCount(msg.getCampaignId());

        // Send to DLQ
        rabbitTemplate.convertAndSend(emailExchange, "email.failed", msg);

        // Record metrics
        metricsService.recordPermanentFailed(msg.getCampaignId(), e.getMessage());
        campaignMetrics.recordPermanentFailure("PERMANENT");
    }

    /**
     * Handle rate-limited errors.
     * Retry with longer delay (2x normal).
     */
    private void handleRateLimitedError(EmailQueueMessage msg, EmailLog emailLog, Exception e) {
        if (msg.getRetryCount() >= msg.getMaxRetries()) {
            handleMaxRetriesExceeded(msg, emailLog, e);
            return;
        }

        // Increment retry count
        msg.setRetryCount(msg.getRetryCount() + 1);

        // Calculate longer delay for rate limit
        long delayMs = retryDelayCalculator.calculateRateLimitDelay(msg.getRetryCount());

        log.info("RATE_LIMITED error for {} - scheduling retry {} in {}ms",
            msg.getRecipientEmail(), msg.getRetryCount(), delayMs);

        // Update email log
        emailLog.markForRetry(e.getMessage());
        emailLogRepository.save(emailLog);

        // Schedule retry (using delayed message or scheduled task)
        scheduleRetry(msg, delayMs);

        // Record metrics
        metricsService.recordRateLimited(msg.getCampaignId());
        metricsService.recordRetried(msg.getCampaignId(), msg.getRetryCount());
        campaignMetrics.recordRetry(msg.getRetryCount());
        campaignMetrics.recordSmtpFailure("RATE_LIMITED");
    }

    /**
     * Handle transient errors (timeout, connection error, etc.)
     * Retry with exponential backoff + jitter.
     */
    private void handleTransientError(EmailQueueMessage msg, EmailLog emailLog, Exception e) {
        if (msg.getRetryCount() >= msg.getMaxRetries()) {
            handleMaxRetriesExceeded(msg, emailLog, e);
            return;
        }

        // Increment retry count
        msg.setRetryCount(msg.getRetryCount() + 1);

        // Calculate delay with backoff + jitter
        long delayMs = retryDelayCalculator.calculateDelay(msg.getRetryCount());

        log.info("TRANSIENT error for {} - scheduling retry {} in {}ms",
            msg.getRecipientEmail(), msg.getRetryCount(), delayMs);

        // Update email log
        emailLog.markForRetry(e.getMessage());
        emailLogRepository.save(emailLog);

        // Schedule retry
        scheduleRetry(msg, delayMs);

        // Record metrics
        metricsService.recordRetried(msg.getCampaignId(), msg.getRetryCount());
        campaignMetrics.recordRetry(msg.getRetryCount());
        campaignMetrics.recordSmtpFailure("TRANSIENT");
    }

    /**
     * Handle max retries exceeded.
     */
    private void handleMaxRetriesExceeded(EmailQueueMessage msg, EmailLog emailLog, Exception e) {
        log.error("Email PERMANENTLY FAILED after {} retries: {}",
            msg.getMaxRetries(), msg.getRecipientEmail());

        // Mark as failed
        emailLog.markAsFailed(e.getMessage(), "MAX_RETRIES_EXCEEDED");
        emailLogRepository.save(emailLog);

        // Update campaign counts (atomic, thread-safe)
        campaignStatsService.incrementFailedCount(msg.getCampaignId());

        // Send to DLQ
        rabbitTemplate.convertAndSend(emailExchange, "email.failed", msg);

        // Record metrics
        metricsService.recordFailed(msg.getCampaignId(), "MAX_RETRIES_EXCEEDED");
        campaignMetrics.recordPermanentFailure("MAX_RETRIES_EXCEEDED");
    }

    /**
     * Schedule a retry with delay.
     *
     * Note: For production, consider using:
     * 1. RabbitMQ Delayed Message Plugin
     * 2. Scheduled task with database polling
     * 3. Redis-based delay queue
     *
     * Current implementation: Send to retry queue immediately
     * (relies on scheduled processor to check nextRetryAt)
     */
    private void scheduleRetry(EmailQueueMessage msg, long delayMs) {
        // Option 1: Simple - send to retry queue, let scheduler handle it
        // The scheduler will check EmailLog.nextRetryAt

        // For immediate retry queue (without plugin):
        rabbitTemplate.convertAndSend(emailExchange, "email.send.retry", msg);

        // Note: With RabbitMQ Delayed Message Plugin, you would do:
        // rabbitTemplate.convertAndSend(emailExchange, "email.send.retry", msg, message -> {
        //     message.getMessageProperties().setDelay((int) delayMs);
        //     return message;
        // });
    }
}
