package com.project.emailcampaign.dto.mapper;

import com.project.emailcampaign.dto.request.CreateEmailProviderRequest;
import com.project.emailcampaign.dto.response.EmailProviderResponse;
import com.project.emailcampaign.entity.EmailProvider;
import org.springframework.stereotype.Component;

@Component
public class EmailProviderMapper {
    
    public EmailProvider toEntity(CreateEmailProviderRequest request) {
        EmailProvider.EmailProviderBuilder builder = EmailProvider.builder()
            .name(request.getName())
            .type(request.getType())
            .description(request.getDescription())
            .config(request.getConfig());
        
        if (request.getIsDefault() != null) {
            builder.isDefault(request.getIsDefault());
        }
        if (request.getPriority() != null) {
            builder.priority(request.getPriority());
        }
        if (request.getRateLimitPerMinute() != null) {
            builder.rateLimitPerMinute(request.getRateLimitPerMinute());
        }
        if (request.getRateLimitPerHour() != null) {
            builder.rateLimitPerHour(request.getRateLimitPerHour());
        }
        if (request.getRateLimitPerDay() != null) {
            builder.rateLimitPerDay(request.getRateLimitPerDay());
        }
        if (request.getDailyQuota() != null) {
            builder.dailyQuota(request.getDailyQuota());
        }
        
        return builder.build();
    }
    
    public EmailProviderResponse toResponse(EmailProvider provider) {
        return EmailProviderResponse.builder()
            .id(provider.getId())
            .name(provider.getName())
            .type(provider.getType())
            .description(provider.getDescription())
            .isActive(provider.getIsActive())
            .isDefault(provider.getIsDefault())
            .priority(provider.getPriority())
            .rateLimitPerMinute(provider.getRateLimitPerMinute())
            .rateLimitPerHour(provider.getRateLimitPerHour())
            .rateLimitPerDay(provider.getRateLimitPerDay())
            .dailyQuota(provider.getDailyQuota())
            .dailySentCount(provider.getDailySentCount())
            .lastHealthCheckStatus(provider.getLastHealthCheckStatus())
            .lastHealthCheckAt(provider.getLastHealthCheckAt())
            .createdAt(provider.getCreatedAt())
            .build();
    }
}