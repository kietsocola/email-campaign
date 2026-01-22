package com.project.emailcampaign.service.impl;

import com.project.emailcampaign.dto.mapper.EmailTemplateMapper;
import com.project.emailcampaign.dto.request.CreateTemplateRequest;
import com.project.emailcampaign.dto.request.UpdateTemplateRequest;
import com.project.emailcampaign.dto.response.EmailTemplateResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.exception.DuplicateResourceException;
import com.project.emailcampaign.exception.ResourceNotFoundException;
import com.project.emailcampaign.service.EmailTemplateService;
import com.project.emailcampaign.entity.EmailTemplate;
import com.project.emailcampaign.entity.User;
import com.project.emailcampaign.repository.EmailTemplateRepository;
import com.project.emailcampaign.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailTemplateServiceImpl implements EmailTemplateService {
    
    private final EmailTemplateRepository templateRepository;
    private final UserRepository userRepository;
    private final EmailTemplateMapper templateMapper;
    
    @Override
    @Transactional
    public EmailTemplateResponse createTemplate(CreateTemplateRequest request, Long userId) {
        log.info("Creating email template: {}", request.getName());
        
        // Check if name already exists
        templateRepository.findByName(request.getName()).ifPresent(t -> {
            throw new DuplicateResourceException("Template name already exists: " + request.getName());
        });
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        
        EmailTemplate template = templateMapper.toEntity(request);
        template.setCreatedBy(user);
        
        EmailTemplate savedTemplate = templateRepository.save(template);
        
        log.info("Template created successfully with ID: {}", savedTemplate.getId());
        return templateMapper.toResponse(savedTemplate);
    }
    
    @Override
    @Transactional(readOnly = true)
    public EmailTemplateResponse getTemplateById(Long id) {
        log.debug("Fetching template by ID: {}", id);
        
        EmailTemplate template = templateRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("EmailTemplate", "id", id));
        
        return templateMapper.toResponse(template);
    }
    
    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmailTemplateResponse> getAllTemplates(Pageable pageable) {
        log.debug("Fetching all templates with pagination: {}", pageable);
        
        Page<EmailTemplate> templatePage = templateRepository.findAll(pageable);
        
        return buildPageResponse(templatePage);
    }
    
    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmailTemplateResponse> getActiveTemplates(Pageable pageable) {
        log.debug("Fetching active templates with pagination: {}", pageable);
        
        Page<EmailTemplate> templatePage = templateRepository.findByIsActiveTrue(pageable);
        
        return buildPageResponse(templatePage);
    }
    
    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmailTemplateResponse> searchTemplates(String keyword, Pageable pageable) {
        log.debug("Searching templates with keyword: {}", keyword);
        
        Page<EmailTemplate> templatePage = templateRepository.search(keyword, pageable);
        
        return buildPageResponse(templatePage);
    }
    
    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmailTemplateResponse> getTemplatesByCategory(String category, Pageable pageable) {
        log.debug("Fetching templates by category: {}", category);
        
        Page<EmailTemplate> templatePage = templateRepository.findByCategory(category, pageable);
        
        return buildPageResponse(templatePage);
    }
    
    @Override
    @Transactional
    public EmailTemplateResponse updateTemplate(Long id, UpdateTemplateRequest request) {
        log.info("Updating template with ID: {}", id);
        
        EmailTemplate template = templateRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("EmailTemplate", "id", id));
        
        // Check name uniqueness if name is being changed
        if (request.getName() != null && !request.getName().equals(template.getName())) {
            templateRepository.findByName(request.getName()).ifPresent(t -> {
                throw new DuplicateResourceException("Template name already exists: " + request.getName());
            });
        }
        
        templateMapper.updateEntity(template, request);
        
        EmailTemplate updatedTemplate = templateRepository.save(template);
        
        log.info("Template updated successfully: {}", id);
        return templateMapper.toResponse(updatedTemplate);
    }
    
    @Override
    @Transactional
    public void deleteTemplate(Long id) {
        log.info("Deleting template with ID: {}", id);
        
        EmailTemplate template = templateRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("EmailTemplate", "id", id));
        
        // Soft delete
        template.softDelete();
        templateRepository.save(template);
        
        log.info("Template soft-deleted successfully: {}", id);
    }
    
    @Override
    @Transactional
    public EmailTemplateResponse cloneTemplate(Long id, String newName, Long userId) {
        log.info("Cloning template ID {} with new name: {}", id, newName);
        
        EmailTemplate originalTemplate = templateRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("EmailTemplate", "id", id));
        
        // Check if new name already exists
        templateRepository.findByName(newName).ifPresent(t -> {
            throw new DuplicateResourceException("Template name already exists: " + newName);
        });
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        
        EmailTemplate clonedTemplate = originalTemplate.cloneTemplate(newName);
        clonedTemplate.setCreatedBy(user);
        
        EmailTemplate savedTemplate = templateRepository.save(clonedTemplate);
        
        log.info("Template cloned successfully with new ID: {}", savedTemplate.getId());
        return templateMapper.toResponse(savedTemplate);
    }
    
    @Override
    @Transactional(readOnly = true)
    public String previewTemplate(Long id, Map<String, Object> variables) {
        log.debug("Previewing template ID: {}", id);
        
        EmailTemplate template = templateRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("EmailTemplate", "id", id));
        
        return template.renderHtmlBody(variables);
    }
    
    // Helper method
    
    private PageResponse<EmailTemplateResponse> buildPageResponse(Page<EmailTemplate> templatePage) {
        List<EmailTemplateResponse> templates = templatePage.getContent().stream()
            .map(templateMapper::toResponse)
            .collect(Collectors.toList());
        
        return PageResponse.<EmailTemplateResponse>builder()
            .content(templates)
            .pageNumber(templatePage.getNumber())
            .pageSize(templatePage.getSize())
            .totalElements(templatePage.getTotalElements())
            .totalPages(templatePage.getTotalPages())
            .isFirst(templatePage.isFirst())
            .isLast(templatePage.isLast())
            .build();
    }
}
