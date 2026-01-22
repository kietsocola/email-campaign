package com.project.emailcampaign.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCampaignRequest {
    private String name;
    private String description;
    private Integer batchSize;
    private Integer rateLimitPerMinute;
    private Integer maxRetries;
    private LocalDateTime scheduledAt;
}