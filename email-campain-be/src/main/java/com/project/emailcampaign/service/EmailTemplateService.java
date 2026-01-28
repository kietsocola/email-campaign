package com.project.emailcampaign.service;

import com.project.emailcampaign.dto.request.CreateTemplateRequest;
import com.project.emailcampaign.dto.request.UpdateTemplateRequest;
import com.project.emailcampaign.dto.response.EmailTemplateResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import org.springframework.data.domain.Pageable;

import java.util.Map;

public interface EmailTemplateService {
    
    EmailTemplateResponse createTemplate(CreateTemplateRequest request, Long userId);
    
    EmailTemplateResponse getTemplateById(Long id);
    
    PageResponse<EmailTemplateResponse> getAllTemplates(Pageable pageable);
    
    PageResponse<EmailTemplateResponse> getActiveTemplates(Pageable pageable);
    
    PageResponse<EmailTemplateResponse> searchTemplates(String keyword, Pageable pageable);
    
    PageResponse<EmailTemplateResponse> getTemplatesByCategory(String category, Pageable pageable);
    
    EmailTemplateResponse updateTemplate(Long id, UpdateTemplateRequest request);
    
    void deleteTemplate(Long id);
    
    EmailTemplateResponse cloneTemplate(Long id, String newName, Long userId);
    
    String previewTemplate(Long id, Map<String, Object> variables);
}