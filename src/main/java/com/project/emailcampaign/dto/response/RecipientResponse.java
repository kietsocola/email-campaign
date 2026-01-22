package com.project.emailcampaign.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecipientResponse {
    private Long id;
    private String email;
    private String fullName;
    private String phone;
    private String company;
    private List<String> tags;
    private Map<String, Object> metadata;
    private Boolean isActive;
    private Boolean isSubscribed;
    private Integer bounceCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}    