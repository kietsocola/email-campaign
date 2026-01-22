package com.project.emailcampaign.controller;

import com.project.emailcampaign.dto.response.ApiResponse;
import com.project.emailcampaign.dto.response.EmailLogResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.service.EmailLogService;
import com.project.emailcampaign.enums.EmailStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/email-logs")
@RequiredArgsConstructor
public class EmailLogController {
    
    private final EmailLogService emailLogService;
    
    @GetMapping("/campaign/{campaignId}")
    public ResponseEntity<ApiResponse<PageResponse<EmailLogResponse>>> getEmailLogsByCampaign(
            @PathVariable Long campaignId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        PageResponse<EmailLogResponse> logs = emailLogService.getEmailLogsByCampaign(campaignId, pageable);
        
        return ResponseEntity.ok(ApiResponse.success(logs));
    }
    
    @GetMapping("/status/{status}")
    public ResponseEntity<ApiResponse<PageResponse<EmailLogResponse>>> getEmailLogsByStatus(
            @PathVariable EmailStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size);
        PageResponse<EmailLogResponse> logs = emailLogService.getEmailLogsByStatus(status, pageable);
        
        return ResponseEntity.ok(ApiResponse.success(logs));
    }
    
    @GetMapping("/campaign/{campaignId}/status/{status}")
    public ResponseEntity<ApiResponse<PageResponse<EmailLogResponse>>> getEmailLogsByCampaignAndStatus(
            @PathVariable Long campaignId,
            @PathVariable EmailStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size);
        PageResponse<EmailLogResponse> logs = emailLogService
            .getEmailLogsByCampaignAndStatus(campaignId, status, pageable);
        
        return ResponseEntity.ok(ApiResponse.success(logs));
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmailLogResponse>> getEmailLogById(@PathVariable Long id) {
        EmailLogResponse log = emailLogService.getEmailLogById(id);
        return ResponseEntity.ok(ApiResponse.success(log));
    }
    
    @PostMapping("/{id}/retry")
    public ResponseEntity<ApiResponse<Void>> retryFailedEmail(@PathVariable Long id) {
        emailLogService.retryFailedEmail(id);
        return ResponseEntity.ok(ApiResponse.success("Email marked for retry", null));
    }
}