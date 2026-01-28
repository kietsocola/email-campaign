package com.project.emailcampaign.controller;

import com.project.emailcampaign.dto.request.CreateTemplateRequest;
import com.project.emailcampaign.dto.request.UpdateTemplateRequest;
import com.project.emailcampaign.dto.response.ApiResponse;
import com.project.emailcampaign.dto.response.EmailTemplateResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.service.EmailTemplateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/templates")
@RequiredArgsConstructor
public class EmailTemplateController {
    
    private final EmailTemplateService templateService;
    
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<EmailTemplateResponse>>> getAllTemplates(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        PageResponse<EmailTemplateResponse> templates = templateService.getAllTemplates(pageable);
        
        return ResponseEntity.ok(ApiResponse.success(templates));
    }
    
    @GetMapping("/active")
    public ResponseEntity<ApiResponse<PageResponse<EmailTemplateResponse>>> getActiveTemplates(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size);
        PageResponse<EmailTemplateResponse> templates = templateService.getActiveTemplates(pageable);
        
        return ResponseEntity.ok(ApiResponse.success(templates));
    }
    
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<PageResponse<EmailTemplateResponse>>> searchTemplates(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size);
        PageResponse<EmailTemplateResponse> templates = templateService.searchTemplates(keyword, pageable);
        
        return ResponseEntity.ok(ApiResponse.success(templates));
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmailTemplateResponse>> getTemplateById(@PathVariable Long id) {
        EmailTemplateResponse template = templateService.getTemplateById(id);
        return ResponseEntity.ok(ApiResponse.success(template));
    }
    
    @PostMapping
    public ResponseEntity<ApiResponse<EmailTemplateResponse>> createTemplate(
            @Valid @RequestBody CreateTemplateRequest request,
            @RequestAttribute("userId") Long userId) {
        
        EmailTemplateResponse template = templateService.createTemplate(request, userId);
        
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.success("Template created successfully", template));
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<EmailTemplateResponse>> updateTemplate(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTemplateRequest request) {
        
        EmailTemplateResponse template = templateService.updateTemplate(id, request);
        return ResponseEntity.ok(ApiResponse.success("Template updated successfully", template));
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteTemplate(@PathVariable Long id) {
        templateService.deleteTemplate(id);
        return ResponseEntity.ok(ApiResponse.success("Template deleted successfully", null));
    }
    
    @PostMapping("/{id}/clone")
    public ResponseEntity<ApiResponse<EmailTemplateResponse>> cloneTemplate(
            @PathVariable Long id,
            @RequestParam String newName,
            @RequestAttribute("userId") Long userId) {
        
        EmailTemplateResponse template = templateService.cloneTemplate(id, newName, userId);
        
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.success("Template cloned successfully", template));
    }
    
    @PostMapping("/{id}/preview")
    public ResponseEntity<ApiResponse<String>> previewTemplate(
            @PathVariable Long id,
            @RequestBody Map<String, Object> variables) {
        
        String preview = templateService.previewTemplate(id, variables);
        return ResponseEntity.ok(ApiResponse.success(preview));
    }
}