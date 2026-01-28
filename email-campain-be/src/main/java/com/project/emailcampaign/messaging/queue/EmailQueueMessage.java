package com.project.emailcampaign.messaging.queue;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailQueueMessage implements Serializable {
    
    private static final long serialVersionUID = 1L;
    
    private Long emailLogId;
    private Long campaignId;
    private String campaignName;
    
    // Recipient info
    private String recipientEmail;
    private String recipientName;
    
    // Email content
    private String subject;
    private String htmlBody;
    
    // Provider info
    private String providerName;
    
    // Retry logic
    private Integer retryCount;
    private Integer maxRetries;
    private LocalDateTime nextRetryAt;
    
    // Timestamps
    private LocalDateTime enqueuedAt;
    
    public void incrementRetryCount() {
        if (this.retryCount == null) {
            this.retryCount = 0;
        }
        this.retryCount++;
    }
    
    public boolean shouldRetry() {
        return this.retryCount < this.maxRetries;
    }
}