package com.project.emailcampaign.controller;

import com.project.emailcampaign.dto.request.CreateCampaignRequest;
import com.project.emailcampaign.dto.request.UpdateCampaignRequest;
import com.project.emailcampaign.dto.response.ApiResponse;
import com.project.emailcampaign.dto.response.CampaignResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.service.CampaignService;
import com.project.emailcampaign.enums.CampaignStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@Slf4j
@RestController
@RequestMapping("/api/v1/campaigns")
@RequiredArgsConstructor
public class CampaignController {
    
    private final CampaignService campaignService;
    
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<CampaignResponse>>> getAllCampaigns(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        PageResponse<CampaignResponse> campaigns = campaignService.getAllCampaigns(pageable);
        
        return ResponseEntity.ok(ApiResponse.success(campaigns));
    }
    
    @GetMapping("/status/{status}")
    public ResponseEntity<ApiResponse<PageResponse<CampaignResponse>>> getCampaignsByStatus(
            @PathVariable CampaignStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size);
        PageResponse<CampaignResponse> campaigns = campaignService.getCampaignsByStatus(status, pageable);
        
        return ResponseEntity.ok(ApiResponse.success(campaigns));
    }
    
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<PageResponse<CampaignResponse>>> searchCampaigns(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size);
        PageResponse<CampaignResponse> campaigns = campaignService.searchCampaigns(keyword, pageable);
        
        return ResponseEntity.ok(ApiResponse.success(campaigns));
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<CampaignResponse>> getCampaignById(@PathVariable Long id) {
        CampaignResponse campaign = campaignService.getCampaignById(id);
        return ResponseEntity.ok(ApiResponse.success(campaign));
    }
    
    @PostMapping
    public ResponseEntity<ApiResponse<CampaignResponse>> createCampaign(
            @Valid @RequestBody CreateCampaignRequest request,
            @RequestAttribute("userId") Long userId) {
        
        CampaignResponse campaign = campaignService.createCampaign(request, userId);
        
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.success("Campaign created successfully", campaign));
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<CampaignResponse>> updateCampaign(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCampaignRequest request) {
        
        CampaignResponse campaign = campaignService.updateCampaign(id, request);
        return ResponseEntity.ok(ApiResponse.success("Campaign updated successfully", campaign));
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteCampaign(@PathVariable Long id) {
        campaignService.deleteCampaign(id);
        return ResponseEntity.ok(ApiResponse.success("Campaign deleted successfully", null));
    }
    
    @PostMapping("/{id}/schedule")
    public ResponseEntity<ApiResponse<CampaignResponse>> scheduleCampaign(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime scheduledAt) {
        
        CampaignResponse campaign = campaignService.scheduleCampaign(id, scheduledAt);
        return ResponseEntity.ok(ApiResponse.success("Campaign scheduled successfully", campaign));
    }
    
    @PostMapping("/{id}/send")
    public ResponseEntity<ApiResponse<CampaignResponse>> sendCampaignNow(@PathVariable Long id) {
        CampaignResponse campaign = campaignService.sendCampaignNow(id);
        return ResponseEntity.ok(ApiResponse.success("Campaign started successfully", campaign));
    }
    
    @PostMapping("/{id}/pause")
    public ResponseEntity<ApiResponse<CampaignResponse>> pauseCampaign(@PathVariable Long id) {
        CampaignResponse campaign = campaignService.pauseCampaign(id);
        return ResponseEntity.ok(ApiResponse.success("Campaign paused successfully", campaign));
    }
    
    @PostMapping("/{id}/resume")
    public ResponseEntity<ApiResponse<CampaignResponse>> resumeCampaign(@PathVariable Long id) {
        CampaignResponse campaign = campaignService.resumeCampaign(id);
        return ResponseEntity.ok(ApiResponse.success("Campaign resumed successfully", campaign));
    }
    
    @PostMapping("/{id}/cancel")
    public ResponseEntity<ApiResponse<CampaignResponse>> cancelCampaign(@PathVariable Long id) {
        CampaignResponse campaign = campaignService.cancelCampaign(id);
        return ResponseEntity.ok(ApiResponse.success("Campaign cancelled successfully", campaign));
    }

    @PostMapping("/{id}/reprocess")
    public ResponseEntity<ApiResponse<Integer>> reprocessPendingEmails(@PathVariable Long id) {
        int count = campaignService.reprocessPendingEmails(id);
        return ResponseEntity.ok(ApiResponse.success(
            String.format("Requeued %d pending emails", count), count));
    }
}