package com.project.emailcampaign.dto.mapper;

import com.project.emailcampaign.dto.response.EmailLogResponse;
import com.project.emailcampaign.entity.EmailLog;
import org.springframework.stereotype.Component;

@Component
public class EmailLogMapper {
    
    public EmailLogResponse toResponse(EmailLog emailLog) {
        return EmailLogResponse.builder()
            .id(emailLog.getId())
            .campaignId(emailLog.getCampaign().getId())
            .campaignName(emailLog.getCampaign().getName())
            .recipientEmail(emailLog.getRecipientEmail())
            .subject(emailLog.getSubject())
            .htmlBody(emailLog.getHtmlBody())
            .status(emailLog.getStatus())
            .providerName(emailLog.getProviderName())
            .providerMessageId(emailLog.getProviderMessageId())
            .retryCount(emailLog.getRetryCount())
            .errorMessage(emailLog.getErrorMessage())
            .errorCode(emailLog.getErrorCode())
            .queuedAt(emailLog.getQueuedAt())
            .sentAt(emailLog.getSentAt())
            .failedAt(emailLog.getFailedAt())
            .createdAt(emailLog.getCreatedAt())
            .build();
    }
}