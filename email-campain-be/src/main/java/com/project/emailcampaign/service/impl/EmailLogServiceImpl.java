package com.project.emailcampaign.service.impl;

import com.project.emailcampaign.dto.mapper.EmailLogMapper;
import com.project.emailcampaign.dto.response.EmailLogResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.exception.ResourceNotFoundException;
import com.project.emailcampaign.messaging.queue.EmailQueueMessage;
import com.project.emailcampaign.service.EmailLogService;
import com.project.emailcampaign.entity.EmailLog;
import com.project.emailcampaign.enums.EmailStatus;
import com.project.emailcampaign.repository.EmailLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Email Log Service implementation.
 *
 * Handles:
 * - Email log queries
 * - Retry queue processing with exponential backoff
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmailLogServiceImpl implements EmailLogService {

    private final EmailLogRepository emailLogRepository;
    private final EmailLogMapper emailLogMapper;
    private final RabbitTemplate rabbitTemplate;

    @Value("${rabbitmq.exchanges.email}")
    private String emailExchange;

    @Override
    @Transactional(readOnly = true)
    public EmailLogResponse getEmailLogById(Long id) {
        log.debug("Fetching email log by ID: {}", id);

        EmailLog emailLog = emailLogRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("EmailLog", "id", id));

        return emailLogMapper.toResponse(emailLog);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmailLogResponse> getEmailLogsByCampaign(Long campaignId, Pageable pageable) {
        log.debug("Fetching email logs by campaign ID: {}", campaignId);

        Page<EmailLog> emailLogPage = emailLogRepository.findByCampaignId(campaignId, pageable);

        return buildPageResponse(emailLogPage);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmailLogResponse> getEmailLogsByStatus(EmailStatus status, Pageable pageable) {
        log.debug("Fetching email logs by status: {}", status);

        Page<EmailLog> emailLogPage = emailLogRepository.findByStatus(status, pageable);

        return buildPageResponse(emailLogPage);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmailLogResponse> getEmailLogsByCampaignAndStatus(
            Long campaignId,
            EmailStatus status,
            Pageable pageable) {
        log.debug("Fetching email logs by campaign ID: {} and status: {}", campaignId, status);

        Page<EmailLog> emailLogPage = emailLogRepository
            .findByCampaignIdAndStatus(campaignId, status, pageable);

        return buildPageResponse(emailLogPage);
    }

    @Override
    @Transactional
    public void retryFailedEmail(Long emailLogId) {
        log.info("Retrying failed email with ID: {}", emailLogId);

        EmailLog emailLog = emailLogRepository.findById(emailLogId)
            .orElseThrow(() -> new ResourceNotFoundException("EmailLog", "id", emailLogId));

        if (!emailLog.getStatus().equals(EmailStatus.FAILED)) {
            throw new IllegalStateException("Can only retry FAILED emails");
        }

        if (!emailLog.canRetry()) {
            throw new IllegalStateException("Max retries reached for email: " + emailLogId);
        }

        // Mark for retry
        emailLog.markForRetry("Manual retry requested");
        emailLogRepository.save(emailLog);

        // Enqueue to retry queue
        enqueueForRetry(emailLog);

        log.info("Email marked for retry: {}", emailLogId);
    }

    /**
     * Process retry queue.
     *
     * Finds emails that:
     * 1. Have status = RETRYING
     * 2. Have nextRetryAt <= now (exponential backoff respected)
     *
     * This ensures retries happen at the correct time with jitter,
     * preventing retry storm.
     */
    @Override
    @Transactional
    public int processRetryQueue() {
        log.debug("Processing retry queue...");

        LocalDateTime now = LocalDateTime.now();
        List<EmailLog> emailsToRetry = emailLogRepository.findEmailsReadyForRetry(now);

        if (emailsToRetry.isEmpty()) {
            return 0;
        }

        log.info("Found {} emails ready for retry (nextRetryAt <= {})",
            emailsToRetry.size(), now);

        int processed = 0;
        for (EmailLog emailLog : emailsToRetry) {
            try {
                enqueueForRetry(emailLog);
                processed++;
            } catch (Exception e) {
                log.error("Failed to enqueue retry for email log ID: {}", emailLog.getId(), e);
            }
        }

        return processed;
    }

    @Override
    @Transactional(readOnly = true)
    public Slice<EmailLogResponse> getEmailLogsByCampaignSlice(Long campaignId, Pageable pageable) {
        log.debug("Fetching email logs slice by campaign ID: {}", campaignId);

        Slice<EmailLog> emailLogSlice = emailLogRepository
            .findSliceByCampaignIdAndStatus(campaignId, EmailStatus.PENDING, pageable);

        return emailLogSlice.map(emailLogMapper::toResponse);
    }

    @Override
    @Transactional
    public void markAsQueued(List<Long> emailLogIds) {
        log.debug("Marking {} email logs as QUEUED", emailLogIds.size());

        List<EmailLog> emailLogs = emailLogRepository.findAllById(emailLogIds);

        for (EmailLog emailLog : emailLogs) {
            emailLog.setStatus(EmailStatus.QUEUED);
            emailLog.setUpdatedAt(LocalDateTime.now());
        }

        emailLogRepository.saveAll(emailLogs);

        log.info("Marked {} email logs as QUEUED", emailLogs.size());
    }

    // ==================== Helper methods ====================

    /**
     * Enqueue an email log for retry.
     */
    private void enqueueForRetry(EmailLog emailLog) {
        EmailQueueMessage msg = EmailQueueMessage.builder()
            .emailLogId(emailLog.getId())
            .campaignId(emailLog.getCampaign().getId())
            .recipientEmail(emailLog.getRecipientEmail())
            .subject(emailLog.getSubject())
            .htmlBody(emailLog.getHtmlBody())
            .providerName(emailLog.getProviderName())
            .retryCount(emailLog.getRetryCount())
            .maxRetries(emailLog.getMaxRetries())
            .enqueuedAt(LocalDateTime.now())
            .build();

        // Send to retry queue (separated from new emails)
        rabbitTemplate.convertAndSend(emailExchange, "email.send.retry", msg);

        log.debug("Re-enqueued email log ID: {} for retry (attempt {})",
            emailLog.getId(), emailLog.getRetryCount());
    }

    private PageResponse<EmailLogResponse> buildPageResponse(Page<EmailLog> emailLogPage) {
        List<EmailLogResponse> emailLogs = emailLogPage.getContent().stream()
            .map(emailLogMapper::toResponse)
            .collect(Collectors.toList());

        return PageResponse.<EmailLogResponse>builder()
            .content(emailLogs)
            .pageNumber(emailLogPage.getNumber())
            .pageSize(emailLogPage.getSize())
            .totalElements(emailLogPage.getTotalElements())
            .totalPages(emailLogPage.getTotalPages())
            .isFirst(emailLogPage.isFirst())
            .isLast(emailLogPage.isLast())
            .build();
    }
}
