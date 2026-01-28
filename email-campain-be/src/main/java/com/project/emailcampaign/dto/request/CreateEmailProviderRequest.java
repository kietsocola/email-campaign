package com.project.emailcampaign.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

import com.project.emailcampaign.enums.ProviderType;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateEmailProviderRequest {
    
    @NotBlank(message = "Provider name is required")
    private String name;
    
    @NotNull(message = "Provider type is required")
    private ProviderType type;
    
    private String description;
    
    @NotNull(message = "Config is required")
    private Map<String, Object> config;
    
    private Boolean isDefault;
    private Integer priority;
    private Integer rateLimitPerMinute;
    private Integer rateLimitPerHour;
    private Integer rateLimitPerDay;
    private Integer dailyQuota;
}