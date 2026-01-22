package com.project.emailcampaign.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

import com.project.emailcampaign.enums.CampaignStatus;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CampaignResponse {
    private Long id;
    private String name;
    private String description;
    private Long templateId;
    private String templateName;
    private CampaignStatus status;
    
    // Scheduling
    private LocalDateTime scheduledAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    
    // Statistics
    private Integer totalRecipients;
    private Integer sentCount;
    private Integer failedCount;
    private Integer pendingCount;
    private Integer bouncedCount;
    private Double successRate;
    private Double completionPercentage;
    
    // Configuration
    private Integer batchSize;
    private Integer rateLimitPerMinute;
    private Integer maxRetries;
    
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}