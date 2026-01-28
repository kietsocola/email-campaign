package com.project.emailcampaign.dto.mapper;

import com.project.emailcampaign.dto.request.CreateTemplateRequest;
import com.project.emailcampaign.dto.request.UpdateTemplateRequest;
import com.project.emailcampaign.dto.response.EmailTemplateResponse;
import com.project.emailcampaign.entity.EmailTemplate;
import org.springframework.stereotype.Component;

@Component
public class EmailTemplateMapper {
    
    public EmailTemplate toEntity(CreateTemplateRequest request) {
        EmailTemplate template = EmailTemplate.builder()
            .name(request.getName())
            .description(request.getDescription())
            .subject(request.getSubject())
            .htmlBody(request.getHtmlBody())
            .plainTextBody(request.getPlainTextBody())
            .category(request.getCategory())
            .tags(request.getTags())
            .build();
        
        // Extract variables from template
        template.setVariables(template.extractVariables());
        
        return template;
    }
    
    public EmailTemplateResponse toResponse(EmailTemplate template) {
        return EmailTemplateResponse.builder()
            .id(template.getId())
            .name(template.getName())
            .description(template.getDescription())
            .subject(template.getSubject())
            .htmlBody(template.getHtmlBody())
            .plainTextBody(template.getPlainTextBody())
            .variables(template.getVariables())
            .category(template.getCategory())
            .tags(template.getTags())
            .isActive(template.getIsActive())
            .version(template.getVersion())
            .usageCount(template.getUsageCount())
            .lastUsedAt(template.getLastUsedAt())
            .createdAt(template.getCreatedAt())
            .updatedAt(template.getUpdatedAt())
            .build();
    }
    
    public void updateEntity(EmailTemplate template, UpdateTemplateRequest request) {
        if (request.getName() != null) {
            template.setName(request.getName());
        }
        if (request.getDescription() != null) {
            template.setDescription(request.getDescription());
        }
        if (request.getSubject() != null) {
            template.setSubject(request.getSubject());
        }
        if (request.getHtmlBody() != null) {
            template.setHtmlBody(request.getHtmlBody());
        }
        if (request.getPlainTextBody() != null) {
            template.setPlainTextBody(request.getPlainTextBody());
        }
        if (request.getCategory() != null) {
            template.setCategory(request.getCategory());
        }
        if (request.getTags() != null) {
            template.setTags(request.getTags());
        }
        if (request.getIsActive() != null) {
            template.setIsActive(request.getIsActive());
        }
        
        // Re-extract variables after update
        template.setVariables(template.extractVariables());
    }
}