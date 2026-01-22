package com.project.emailcampaign.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

import com.project.emailcampaign.enums.ProviderType;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailProviderResponse {
    private Long id;
    private String name;
    private ProviderType type;
    private String description;
    private Boolean isActive;
    private Boolean isDefault;
    private Integer priority;
    private Integer rateLimitPerMinute;
    private Integer rateLimitPerHour;
    private Integer rateLimitPerDay;
    private Integer dailyQuota;
    private Integer dailySentCount;
    private String lastHealthCheckStatus;
    private LocalDateTime lastHealthCheckAt;
    private LocalDateTime createdAt;
}