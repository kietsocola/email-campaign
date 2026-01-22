package com.project.emailcampaign.service.impl;

import com.project.emailcampaign.dto.mapper.EmailProviderMapper;
import com.project.emailcampaign.dto.request.CreateEmailProviderRequest;
import com.project.emailcampaign.dto.response.EmailProviderResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.exception.BadRequestException;
import com.project.emailcampaign.exception.DuplicateResourceException;
import com.project.emailcampaign.exception.ResourceNotFoundException;
import com.project.emailcampaign.service.EmailProviderService;
import com.project.emailcampaign.entity.EmailProvider;
import com.project.emailcampaign.entity.User;
import com.project.emailcampaign.repository.EmailProviderRepository;
import com.project.emailcampaign.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailProviderServiceImpl implements EmailProviderService {
    
    private final EmailProviderRepository providerRepository;
    private final UserRepository userRepository;
    private final EmailProviderMapper providerMapper;
    
    @Override
    @Transactional
    public EmailProviderResponse createProvider(CreateEmailProviderRequest request, Long userId) {
        log.info("Creating email provider: {}", request.getName());
        
        // Check if name already exists
        providerRepository.findByName(request.getName()).ifPresent(p -> {
            throw new DuplicateResourceException("Provider name already exists: " + request.getName());
        });
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        
        EmailProvider provider = providerMapper.toEntity(request);
        provider.setCreatedBy(user);
        
        // If this is marked as default, unset other defaults
        if (Boolean.TRUE.equals(request.getIsDefault())) {
            unsetDefaultProvider();
        }
        
        // TODO: Encrypt provider config before saving
        
        EmailProvider savedProvider = providerRepository.save(provider);
        
        log.info("Provider created successfully with ID: {}", savedProvider.getId());
        return providerMapper.toResponse(savedProvider);
    }
    
    @Override
    @Transactional(readOnly = true)
    public EmailProviderResponse getProviderById(Long id) {
        log.debug("Fetching provider by ID: {}", id);
        
        EmailProvider provider = providerRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("EmailProvider", "id", id));
        
        return providerMapper.toResponse(provider);
    }
    
    @Override
    @Transactional(readOnly = true)
    public EmailProviderResponse getDefaultProvider() {
        log.debug("Fetching default provider");
        
        EmailProvider provider = providerRepository.findByIsDefaultTrue()
            .orElseThrow(() -> new ResourceNotFoundException("No default email provider configured"));
        
        return providerMapper.toResponse(provider);
    }
    
    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmailProviderResponse> getAllProviders(Pageable pageable) {
        log.debug("Fetching all providers with pagination: {}", pageable);
        
        Page<EmailProvider> providerPage = providerRepository.findAll(pageable);
        
        return buildPageResponse(providerPage);
    }
    
    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmailProviderResponse> getActiveProviders(Pageable pageable) {
        log.debug("Fetching active providers");
        
        List<EmailProvider> providers = providerRepository.findByIsActiveTrue();
        
        List<EmailProviderResponse> providerResponses = providers.stream()
            .map(providerMapper::toResponse)
            .collect(Collectors.toList());
        
        return PageResponse.<EmailProviderResponse>builder()
            .content(providerResponses)
            .pageNumber(0)
            .pageSize(providers.size())
            .totalElements((long) providers.size())
            .totalPages(1)
            .isFirst(true)
            .isLast(true)
            .build();
    }
    
    @Override
    @Transactional
    public EmailProviderResponse setDefaultProvider(Long id) {
        log.info("Setting provider {} as default", id);
        
        EmailProvider provider = providerRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("EmailProvider", "id", id));
        
        if (!provider.getIsActive()) {
            throw new BadRequestException("Cannot set inactive provider as default");
        }
        
        // Unset current default
        unsetDefaultProvider();
        
        // Set new default
        provider.setIsDefault(true);
        EmailProvider updatedProvider = providerRepository.save(provider);
        
        log.info("Provider {} set as default", id);
        return providerMapper.toResponse(updatedProvider);
    }
    
    @Override
    @Transactional
    public void deleteProvider(Long id) {
        log.info("Deleting provider with ID: {}", id);
        
        EmailProvider provider = providerRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("EmailProvider", "id", id));
        
        if (Boolean.TRUE.equals(provider.getIsDefault())) {
            throw new BadRequestException("Cannot delete default provider. Set another provider as default first.");
        }
        
        // Soft delete
        provider.softDelete();
        providerRepository.save(provider);
        
        log.info("Provider soft-deleted successfully: {}", id);
    }
    
    @Override
    @Transactional
    public void testProviderConnection(Long id) {
        log.info("Testing provider connection for ID: {}", id);
        
        EmailProvider provider = providerRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("EmailProvider", "id", id));
        
        // TODO: Implement actual connection test based on provider type
        
        boolean isHealthy = true; // Placeholder
        
        provider.updateHealthStatus(isHealthy);
        providerRepository.save(provider);
        
        log.info("Provider connection test completed. Healthy: {}", isHealthy);
    }
    
    // Helper methods
    
    private void unsetDefaultProvider() {
        providerRepository.findByIsDefaultTrue().ifPresent(p -> {
            p.setIsDefault(false);
            providerRepository.save(p);
        });
    }
    
    private PageResponse<EmailProviderResponse> buildPageResponse(Page<EmailProvider> providerPage) {
        List<EmailProviderResponse> providers = providerPage.getContent().stream()
            .map(providerMapper::toResponse)
            .collect(Collectors.toList());
        
        return PageResponse.<EmailProviderResponse>builder()
            .content(providers)
            .pageNumber(providerPage.getNumber())
            .pageSize(providerPage.getSize())
            .totalElements(providerPage.getTotalElements())
            .totalPages(providerPage.getTotalPages())
            .isFirst(providerPage.isFirst())
            .isLast(providerPage.isLast())
            .build();
    }
}