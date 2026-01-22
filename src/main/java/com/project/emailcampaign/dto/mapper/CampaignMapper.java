package com.project.emailcampaign.dto.mapper;

import com.project.emailcampaign.dto.request.CreateCampaignRequest;
import com.project.emailcampaign.dto.response.CampaignResponse;
import com.project.emailcampaign.entity.Campaign;
import com.project.emailcampaign.entity.EmailProvider;
import com.project.emailcampaign.entity.EmailTemplate;
import org.springframework.stereotype.Component;

@Component
public class CampaignMapper {
    
    public Campaign toEntity(CreateCampaignRequest request, EmailTemplate template, EmailProvider provider) {
        Campaign.CampaignBuilder builder = Campaign.builder()
            .name(request.getName())
            .description(request.getDescription())
            .template(template)
            .recipientFilter(request.getRecipientFilter())
            .scheduledAt(request.getScheduledAt());
        
        if (request.getBatchSize() != null) {
            builder.batchSize(request.getBatchSize());
        }
        if (request.getRateLimitPerMinute() != null) {
            builder.rateLimitPerMinute(request.getRateLimitPerMinute());
        }
        if (request.getMaxRetries() != null) {
            builder.maxRetries(request.getMaxRetries());
        }
        if (provider != null) {
            builder.preferredProvider(provider);
        }
        
        return builder.build();
    }
    
    public CampaignResponse toResponse(Campaign campaign) {
        return CampaignResponse.builder()
            .id(campaign.getId())
            .name(campaign.getName())
            .description(campaign.getDescription())
            .templateId(campaign.getTemplate().getId())
            .templateName(campaign.getTemplate().getName())
            .status(campaign.getStatus())
            .scheduledAt(campaign.getScheduledAt())
            .startedAt(campaign.getStartedAt())
            .completedAt(campaign.getCompletedAt())
            .totalRecipients(campaign.getTotalRecipients())
            .sentCount(campaign.getSentCount())
            .failedCount(campaign.getFailedCount())
            .pendingCount(campaign.getPendingCount())
            .bouncedCount(campaign.getBouncedCount())
            .successRate(campaign.getSuccessRate())
            .completionPercentage(campaign.getCompletionPercentage())
            .batchSize(campaign.getBatchSize())
            .rateLimitPerMinute(campaign.getRateLimitPerMinute())
            .maxRetries(campaign.getMaxRetries())
            .createdAt(campaign.getCreatedAt())
            .updatedAt(campaign.getUpdatedAt())
            .build();
    }
}