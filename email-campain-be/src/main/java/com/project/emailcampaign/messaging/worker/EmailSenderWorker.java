package com.project.emailcampaign.messaging.worker;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.project.emailcampaign.email.provider.EmailMessage;
import com.project.emailcampaign.email.provider.EmailProvider;
import com.project.emailcampaign.email.provider.EmailProviderFactory;
import com.project.emailcampaign.entity.EmailLog;
import com.project.emailcampaign.enums.EmailStatus;
import com.project.emailcampaign.messaging.queue.EmailQueueMessage;
import com.project.emailcampaign.repository.EmailLogRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@RequiredArgsConstructor
@Slf4j
public class EmailSenderWorker {
    
    private final EmailProviderFactory emailProviderFactory;
    private final EmailLogRepository emailLogRepository;
    private final RabbitTemplate rabbitTemplate;
    private final RateLimiterService rateLimiterService;
    
    @Value("${rabbitmq.exchanges.email}")
    private String emailExchange;
    
    @RabbitListener(
        queues = "${rabbitmq.queues.email-send}",
        concurrency = "5-10" // 5 to 10 concurrent workers
    )
    public void sendEmail(EmailQueueMessage emailQueueMessage) {
        EmailProvider emailProvider = emailProviderFactory.getProviderWithFailover();
        log.info("Sending email to: {}", emailQueueMessage.getRecipientEmail());
        EmailLog emailLog = emailLogRepository.findById(emailQueueMessage.getEmailLogId())
        .orElseThrow();
        if (emailLog.getStatus() != EmailStatus.PENDING && 
            emailLog.getStatus() != EmailStatus.RETRYING) {
            log.warn("EmailLog {} is not in a sendable state: {}", 
                emailLog.getId(), emailLog.getStatus());
            return;
        }
        try {
            // Rate limiting (optional)
            rateLimiterService.acquire(emailQueueMessage.getCampaignId());
            
            // Send email
            EmailMessage emailMessage = EmailMessage.builder()
                .to(emailQueueMessage.getRecipientEmail())
                .from("kietdev27@gmail.com")
                .subject(emailQueueMessage.getSubject())
                .htmlBody(emailQueueMessage.getHtmlBody())
                .build();
            String idMessage = emailProvider.send(emailMessage);
            emailLog.markAsSent(idMessage);
            emailLogRepository.save(emailLog);
            log.info("Email sent successfully to: {}", emailQueueMessage.getRecipientEmail());

        } catch (Exception e) {
            log.error("Failed to send email to {}: {}", 
                emailQueueMessage.getRecipientEmail(), e.getMessage());
            
            // Retry logic
            if (emailQueueMessage.getRetryCount() < emailQueueMessage.getMaxRetries()) {
                emailQueueMessage.setRetryCount(emailQueueMessage.getRetryCount() + 1);
                
                rabbitTemplate.convertAndSend(
                    emailExchange,
                    "email.retry",
                    emailQueueMessage
                );
                
                log.info("Email queued for retry ({}/{}): {}", 
                    emailQueueMessage.getRetryCount(), 
                    emailQueueMessage.getMaxRetries(),
                    emailQueueMessage.getRecipientEmail());
            
            emailLog.markForRetry(e.getMessage());
            emailLogRepository.save(emailLog);

            } else {
                // Max retries reached - log as failed
                emailLog.markAsFailed(e.getMessage(), e.getClass().getSimpleName());
                emailLogRepository.save(emailLog);

                rabbitTemplate.convertAndSend(
                    emailExchange,
                    "email.failed",
                    emailQueueMessage
                );
                
                log.error("Email permanently failed after {} retries: {}", 
                    emailQueueMessage.getMaxRetries(),
                    emailQueueMessage.getRecipientEmail());
            }
        }
    }
}