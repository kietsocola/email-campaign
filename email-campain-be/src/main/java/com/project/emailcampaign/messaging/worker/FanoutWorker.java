package com.project.emailcampaign.messaging.worker;

import java.time.LocalDateTime;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Component;

import com.project.emailcampaign.dto.response.EmailLogResponse;
import com.project.emailcampaign.messaging.queue.CampaignMessage;
import com.project.emailcampaign.messaging.queue.EmailQueueMessage;
import com.project.emailcampaign.metrics.EmailCampaignMetrics;
import com.project.emailcampaign.service.EmailLogService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Fanout Worker with pacing.
 *
 * Improvements:
 * 1. Pacing: Controls the rate of emails pushed to queue
 * 2. Sends to email.send.new queue (separated from retry)
 * 3. Batch pacing: Acquires permits for entire batch before sending
 *
 * Why pacing is important:
 * - Without pacing: 500k emails pushed to queue in seconds
 * - Queue spikes, workers scale suddenly, SMTP overwhelmed
 * - With pacing: Controlled push rate (e.g., 1000/second)
 * - Smooth queue depth, gradual worker scaling, stable system
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FanoutWorker {

    private final EmailLogService emailLogService;
    private final RabbitTemplate rabbitTemplate;
    private final FanoutPacingService pacingService;
    private final EmailCampaignMetrics campaignMetrics;

    @Value("${rabbitmq.exchanges.email}")
    private String emailExchange;

    @Value("${app.fanout.batch-size:100}")
    private int batchSize;

    @RabbitListener(queues = "${rabbitmq.queues.campaign-created}", concurrency = "2-5")
    public void handleCampaignCreated(CampaignMessage campaignMessage) {
        log.info("=== FanoutWorker received campaign message: campaignId={}, totalRecipients={} ===",
            campaignMessage.getCampaignId(), campaignMessage.getTotalRecipients());

        long startTime = System.currentTimeMillis();
        // Always use page 0 because after markAsQueued, remaining PENDING emails shift up
        Pageable pageable = PageRequest.of(0, batchSize);
        int totalProcessed = 0;
        int batchNumber = 0;
        int currentBatchSize;

        do {
            Slice<EmailLogResponse> slice = emailLogService
                    .getEmailLogsByCampaignSlice(campaignMessage.getCampaignId(), pageable);

            currentBatchSize = slice.getContent().size();
            if (currentBatchSize == 0) {
                break;
            }

            // Mark as QUEUED to prevent duplicate when reprocessPendingEmails runs
            emailLogService.markAsQueued(
                slice.getContent().stream().map(EmailLogResponse::getId).toList()
            );

            batchNumber++;
            log.debug("Processing batch {} with {} email logs for campaign {}",
                batchNumber, currentBatchSize, campaignMessage.getCampaignId());

            // Apply pacing BEFORE sending batch to queue
            // This prevents queue spike by controlling push rate
            pacingService.acquireBatch(currentBatchSize);

            // Send batch to queue
            for (EmailLogResponse emailLog : slice.getContent()) {
                EmailQueueMessage msg = EmailQueueMessage.builder()
                        .emailLogId(emailLog.getId())
                        .campaignId(campaignMessage.getCampaignId())
                        .recipientEmail(emailLog.getRecipientEmail())
                        .subject(emailLog.getSubject())
                        .htmlBody(emailLog.getHtmlBody())
                        .providerName(emailLog.getProviderName())
                        .retryCount(0)
                        .maxRetries(3)
                        .enqueuedAt(LocalDateTime.now())
                        .build();

                // Send to NEW email queue (not retry queue)
                long enqueueStart = System.nanoTime();
                rabbitTemplate.convertAndSend(emailExchange, "email.send.new", msg);
                campaignMetrics.recordEnqueueWithDuration(System.nanoTime() - enqueueStart);
            }

            // Record batch size metric
            campaignMetrics.recordBatchSize(currentBatchSize);

            totalProcessed += currentBatchSize;
            // Don't increment page - always query page 0
            // because markAsQueued changes the dataset (PENDING → QUEUED)

            // Log progress every 10 batches
            if (batchNumber % 10 == 0) {
                log.info("Fanout progress: {} emails queued for campaign {}",
                    totalProcessed, campaignMessage.getCampaignId());
            }

        } while (currentBatchSize == batchSize); // Continue while batch is full

        long elapsedMs = System.currentTimeMillis() - startTime;
        double throughput = totalProcessed > 0 ? (totalProcessed * 1000.0 / elapsedMs) : 0;

        // Record fanout metrics
        campaignMetrics.recordFanoutComplete(campaignMessage.getCampaignId(), totalProcessed, elapsedMs);

        log.info("=== FanoutWorker completed: {} emails queued for campaign {} in {}ms (throughput: {}/s) ===",
            totalProcessed, campaignMessage.getCampaignId(), elapsedMs, String.format("%.1f", throughput));
    }
}
