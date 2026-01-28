package com.project.emailcampaign.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

import com.project.emailcampaign.enums.EmailStatus;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailLogResponse {
    private Long id;
    private Long campaignId;
    private String campaignName;
    private String recipientEmail;
    private String subject;
    private String htmlBody;
    private EmailStatus status;
    private String providerName;
    private String providerMessageId;
    private Integer retryCount;
    private String errorMessage;
    private String errorCode;
    private LocalDateTime queuedAt;
    private LocalDateTime sentAt;
    private LocalDateTime failedAt;
    private LocalDateTime createdAt;
}