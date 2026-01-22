package com.project.emailcampaign.service;

import com.project.emailcampaign.dto.request.CreateEmailProviderRequest;
import com.project.emailcampaign.dto.response.EmailProviderResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import org.springframework.data.domain.Pageable;

public interface EmailProviderService {
    
    EmailProviderResponse createProvider(CreateEmailProviderRequest request, Long userId);
    
    EmailProviderResponse getProviderById(Long id);
    
    EmailProviderResponse getDefaultProvider();
    
    PageResponse<EmailProviderResponse> getAllProviders(Pageable pageable);
    
    PageResponse<EmailProviderResponse> getActiveProviders(Pageable pageable);
    
    EmailProviderResponse setDefaultProvider(Long id);
    
    void deleteProvider(Long id);
    
    void testProviderConnection(Long id);
}