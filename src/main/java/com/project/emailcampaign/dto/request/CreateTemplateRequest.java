package com.project.emailcampaign.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateTemplateRequest {
    
    @NotBlank(message = "Template name is required")
    private String name;
    
    private String description;
    
    @NotBlank(message = "Subject is required")
    private String subject;
    
    @NotBlank(message = "HTML body is required")
    private String htmlBody;
    
    private String plainTextBody;
    private String category;
    private List<String> tags;
}