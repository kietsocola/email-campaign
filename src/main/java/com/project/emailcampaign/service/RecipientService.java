package com.project.emailcampaign.service;

import com.project.emailcampaign.dto.request.CreateRecipientRequest;
import com.project.emailcampaign.dto.request.UpdateRecipientRequest;
import com.project.emailcampaign.dto.response.ImportResultResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.dto.response.RecipientResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface RecipientService {
    
    RecipientResponse createRecipient(CreateRecipientRequest request, Long userId);
    
    RecipientResponse getRecipientById(Long id);
    
    RecipientResponse getRecipientByEmail(String email);
    
    PageResponse<RecipientResponse> getAllRecipients(Pageable pageable);
    
    PageResponse<RecipientResponse> searchRecipients(String keyword, Pageable pageable);
        
    RecipientResponse updateRecipient(Long id, UpdateRecipientRequest request);
    
    void deleteRecipient(Long id);
    
    ImportResultResponse importFromCsv(MultipartFile file, List<String> defaultTags, Long userId);
    
    byte[] exportToCsv(List<Long> recipientIds);
    
    Long countActiveRecipients();
}