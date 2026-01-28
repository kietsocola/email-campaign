package com.project.emailcampaign.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateTemplateRequest {
    private String name;
    private String description;
    private String subject;
    private String htmlBody;
    private String plainTextBody;
    private String category;
    private List<String> tags;
    private Boolean isActive;
}