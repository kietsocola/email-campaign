package com.project.emailcampaign.controller;

import com.project.emailcampaign.dto.request.CreateRecipientRequest;
import com.project.emailcampaign.dto.request.UpdateRecipientRequest;
import com.project.emailcampaign.dto.response.ApiResponse;
import com.project.emailcampaign.dto.response.ImportResultResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.dto.response.RecipientResponse;
import com.project.emailcampaign.service.RecipientService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/recipients")
@RequiredArgsConstructor
public class RecipientController {
    
    private final RecipientService recipientService;
    
    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<RecipientResponse>>> getAllRecipients(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction) {
        
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));
        PageResponse<RecipientResponse> recipients = recipientService.getAllRecipients(pageable);
        
        return ResponseEntity.ok(ApiResponse.success(recipients));
    }
    
    @GetMapping("/search")
    public ResponseEntity<ApiResponse<PageResponse<RecipientResponse>>> searchRecipients(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        
        Pageable pageable = PageRequest.of(page, size);
        PageResponse<RecipientResponse> recipients = recipientService.searchRecipients(keyword, pageable);
        
        return ResponseEntity.ok(ApiResponse.success(recipients));
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<RecipientResponse>> getRecipientById(@PathVariable Long id) {
        RecipientResponse recipient = recipientService.getRecipientById(id);
        return ResponseEntity.ok(ApiResponse.success(recipient));
    }
    
    @PostMapping
    public ResponseEntity<ApiResponse<RecipientResponse>> createRecipient(
            @Valid @RequestBody CreateRecipientRequest request,
            @RequestAttribute("userId") Long userId) {
        
        RecipientResponse recipient = recipientService.createRecipient(request, userId);
        
        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.success("Recipient created successfully", recipient));
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<RecipientResponse>> updateRecipient(
            @PathVariable Long id,
            @Valid @RequestBody UpdateRecipientRequest request) {
        
        RecipientResponse recipient = recipientService.updateRecipient(id, request);
        return ResponseEntity.ok(ApiResponse.success("Recipient updated successfully", recipient));
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteRecipient(@PathVariable Long id) {
        recipientService.deleteRecipient(id);
        return ResponseEntity.ok(ApiResponse.success("Recipient deleted successfully", null));
    }
    
    @PostMapping("/import")
    public ResponseEntity<ApiResponse<ImportResultResponse>> importRecipients(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) List<String> defaultTags,
            @RequestAttribute("userId") Long userId) {
        
        ImportResultResponse result = recipientService.importFromCsv(file, defaultTags, userId);
        
        return ResponseEntity.ok(ApiResponse.success("Import completed", result));
    }
    
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportRecipients(
            @RequestParam(required = false) List<Long> recipientIds) {
        
        byte[] csvData = recipientService.exportToCsv(recipientIds);
        
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("text/csv"));
        headers.setContentDispositionFormData("attachment", "recipients.csv");
        
        return ResponseEntity.ok()
            .headers(headers)
            .body(csvData);
    }
}