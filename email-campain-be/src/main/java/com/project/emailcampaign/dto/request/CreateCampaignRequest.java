package com.project.emailcampaign.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCampaignRequest {
    
    @NotBlank(message = "Campaign name is required")
    private String name;
    
    private String description;
    
    @NotNull(message = "Template ID is required")
    private Long templateId;
    
    // Recipient selection (either IDs or filter)
    private List<Long> recipientIds;
    private Map<String, Object> recipientFilter; // {"tags": ["customer"]}
    
    // Configuration
    private Integer batchSize;
    private Integer rateLimitPerMinute;
    private Integer maxRetries;
    private Long preferredProviderId;
    
    // Scheduling
    private LocalDateTime scheduledAt;
}