package com.project.emailcampaign.controller;

import com.project.emailcampaign.dto.request.CreateEmailProviderRequest;
import com.project.emailcampaign.dto.response.ApiResponse;
import com.project.emailcampaign.dto.response.EmailProviderResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.service.EmailProviderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/providers")
@RequiredArgsConstructor
public class EmailProviderController {
    
    private final EmailProviderService providerService;
    
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<EmailProviderResponse>>> getAllProviders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size);
        PageResponse<EmailProviderResponse> providers = providerService.getAllProviders(pageable);
        
        return ResponseEntity.ok(ApiResponse.success(providers));
    }
    
    @GetMapping("/active")
    public ResponseEntity<ApiResponse<PageResponse<EmailProviderResponse>>> getActiveProviders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size);
        PageResponse<EmailProviderResponse> providers = providerService.getActiveProviders(pageable);
        
        return ResponseEntity.ok(ApiResponse.success(providers));
    }
    
    @GetMapping("/default")
    public ResponseEntity<ApiResponse<EmailProviderResponse>> getDefaultProvider() {
        EmailProviderResponse provider = providerService.getDefaultProvider();
        return ResponseEntity.ok(ApiResponse.success(provider));
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmailProviderResponse>> getProviderById(@PathVariable Long id) {
        EmailProviderResponse provider = providerService.getProviderById(id);
        return ResponseEntity.ok(ApiResponse.success(provider));
    }
    
    @PostMapping
    public ResponseEntity<ApiResponse<EmailProviderResponse>> createProvider(
            @Valid @RequestBody CreateEmailProviderRequest request,
            @RequestAttribute("userId") Long userId) {
        
        EmailProviderResponse provider = providerService.createProvider(request, userId);
        
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.success("Provider created successfully", provider));
    }
    
    @PostMapping("/{id}/set-default")
    public ResponseEntity<ApiResponse<EmailProviderResponse>> setDefaultProvider(@PathVariable Long id) {
        EmailProviderResponse provider = providerService.setDefaultProvider(id);
        return ResponseEntity.ok(ApiResponse.success("Provider set as default", provider));
    }
    
    @PostMapping("/{id}/test")
    public ResponseEntity<ApiResponse<Void>> testProviderConnection(@PathVariable Long id) {
        providerService.testProviderConnection(id);
        return ResponseEntity.ok(ApiResponse.success("Connection test completed", null));
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteProvider(@PathVariable Long id) {
        providerService.deleteProvider(id);
        return ResponseEntity.ok(ApiResponse.success("Provider deleted successfully", null));
    }
}