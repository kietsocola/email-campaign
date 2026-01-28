package com.project.emailcampaign.messaging.worker;

import java.time.LocalDateTime;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Component;

import com.project.emailcampaign.dto.response.EmailLogResponse;
import com.project.emailcampaign.messaging.queue.CampaignMessage;
import com.project.emailcampaign.messaging.queue.EmailQueueMessage;
import com.project.emailcampaign.service.EmailLogService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class FanoutWorker {
    private final EmailLogService emailLogService;
    private final RabbitTemplate rabbitTemplate;

    @RabbitListener(queues = "${rabbitmq.queues.campaign-created}", concurrency = "2-5")
    public void handleCampaignCreated(CampaignMessage campaignMessage) {
        log.info("=== FanoutWorker received campaign message: campaignId={}, totalRecipients={} ===",
            campaignMessage.getCampaignId(), campaignMessage.getTotalRecipients());

        Pageable pageable = PageRequest.of(0, 100);
        Slice<EmailLogResponse> slice;
        int totalProcessed = 0;

        do {
            slice = emailLogService
                    .getEmailLogsByCampaignSlice(campaignMessage.getCampaignId(), pageable);

            log.info("Fetched {} email logs for campaign {}",
                slice.getContent().size(), campaignMessage.getCampaignId());

            slice.getContent().forEach(emailLog -> {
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

                rabbitTemplate.convertAndSend("email_exchange", "email.send", msg);
                log.debug("Sent email message to queue for recipient: {}", emailLog.getRecipientEmail());
            });

            totalProcessed += slice.getContent().size();
            pageable = slice.nextPageable();

        } while (slice.hasNext());

        log.info("=== FanoutWorker completed: processed {} email logs for campaign {} ===",
            totalProcessed, campaignMessage.getCampaignId());
    }
}