package com.project.emailcampaign.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRecipientRequest {
    private String fullName;
    private String phone;
    private String company;
    private List<String> tags;
    private Map<String, Object> metadata;
    private Boolean isActive;
    private Boolean isSubscribed;
}