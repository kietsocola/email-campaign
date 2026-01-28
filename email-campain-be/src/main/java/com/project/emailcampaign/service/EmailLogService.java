package com.project.emailcampaign.service;

import com.project.emailcampaign.dto.response.EmailLogResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.enums.EmailStatus;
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
    
    void processRetryQueue();

    Slice<EmailLogResponse> getEmailLogsByCampaignSlice(Long campaignId, Pageable pageable);
}