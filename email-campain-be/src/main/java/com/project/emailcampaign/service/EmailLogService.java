package com.project.emailcampaign.service;

import com.project.emailcampaign.dto.response.EmailLogResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.enums.EmailStatus;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

public interface EmailLogService {

    EmailLogResponse getEmailLogById(Long id);

    PageResponse<EmailLogResponse> getEmailLogsByCampaign(Long campaignId, Pageable pageable);

    PageResponse<EmailLogResponse> getEmailLogsByStatus(EmailStatus status, Pageable pageable);

    PageResponse<EmailLogResponse> getEmailLogsByCampaignAndStatus(
        Long campaignId,
        EmailStatus status,
        Pageable pageable
    );

    void retryFailedEmail(Long emailLogId);

    /**
     * Process retry queue.
     * Finds emails with status RETRYING and nextRetryAt <= now,
     * then re-enqueues them to the retry queue.
     *
     * @return Number of emails processed
     */
    int processRetryQueue();

    Slice<EmailLogResponse> getEmailLogsByCampaignSlice(Long campaignId, Pageable pageable);

    void markAsQueued(List<Long> emailLogIds);
}
