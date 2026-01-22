package com.project.emailcampaign.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailTemplateResponse {
    private Long id;
    private String name;
    private String description;
    private String subject;
    private String htmlBody;
    private String plainTextBody;
    private List<String> variables;
    private String category;
    private List<String> tags;
    private Boolean isActive;
    private Integer version;
    private Integer usageCount;
    private LocalDateTime lastUsedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}