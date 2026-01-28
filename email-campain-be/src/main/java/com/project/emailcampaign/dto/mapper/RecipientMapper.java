package com.project.emailcampaign.dto.mapper;

import com.project.emailcampaign.dto.request.CreateRecipientRequest;
import com.project.emailcampaign.dto.request.UpdateRecipientRequest;
import com.project.emailcampaign.dto.response.RecipientResponse;
import com.project.emailcampaign.entity.Recipient;
import org.springframework.stereotype.Component;

@Component
public class RecipientMapper {
    
    public Recipient toEntity(CreateRecipientRequest request) {
        return Recipient.builder()
            .email(request.getEmail())
            .fullName(request.getFullName())
            .phone(request.getPhone())
            .company(request.getCompany())
            .tags(request.getTags())
            .metadata(request.getMetadata())
            .build();
    }
    
    public RecipientResponse toResponse(Recipient recipient) {
        return RecipientResponse.builder()
            .id(recipient.getId())
            .email(recipient.getEmail())
            .fullName(recipient.getFullName())
            .phone(recipient.getPhone())
            .company(recipient.getCompany())
            .tags(recipient.getTags())
            .metadata(recipient.getMetadata())
            .isActive(recipient.getIsActive())
            .isSubscribed(recipient.getIsSubscribed())
            .bounceCount(recipient.getBounceCount())
            .createdAt(recipient.getCreatedAt())
            .updatedAt(recipient.getUpdatedAt())
            .build();
    }
    
    public void updateEntity(Recipient recipient, UpdateRecipientRequest request) {
        if (request.getFullName() != null) {
            recipient.setFullName(request.getFullName());
        }
        if (request.getPhone() != null) {
            recipient.setPhone(request.getPhone());
        }
        if (request.getCompany() != null) {
            recipient.setCompany(request.getCompany());
        }
        if (request.getTags() != null) {
            recipient.setTags(request.getTags());
        }
        if (request.getMetadata() != null) {
            recipient.setMetadata(request.getMetadata());
        }
        if (request.getIsActive() != null) {
            recipient.setIsActive(request.getIsActive());
        }
        if (request.getIsSubscribed() != null) {
            if (Boolean.TRUE.equals(request.getIsSubscribed())) {
                recipient.resubscribe();
            } else {
                recipient.unsubscribe();
            }
        }
    }
}