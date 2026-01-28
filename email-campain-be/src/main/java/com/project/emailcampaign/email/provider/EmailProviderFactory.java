package com.project.emailcampaign.email.provider;

import com.project.emailcampaign.entity.EmailProvider;
import com.project.emailcampaign.repository.EmailProviderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class EmailProviderFactory {
    
    private final List<com.project.emailcampaign.email.provider.EmailProvider> providers;
    private final EmailProviderRepository providerRepository;
    
    /**
     * Get default email provider from database
     */
    public com.project.emailcampaign.email.provider.EmailProvider getProvider() {
        EmailProvider config = providerRepository.findByIsDefaultTrue()
            .orElseThrow(() -> new RuntimeException("No default provider configured"));
        
        return getProvider(config.getType().name());
    }
    
    /**
     * Get specific email provider by name
     */
    public com.project.emailcampaign.email.provider.EmailProvider getProvider(String providerName) {
        return providers.stream()
            .filter(p -> p.getProviderName().equalsIgnoreCase(providerName))
            .findFirst()
            .orElseThrow(() -> new RuntimeException("Provider not found: " + providerName));
    }
    
    /**
     * Get provider by priority (for failover)
     */
    public com.project.emailcampaign.email.provider.EmailProvider getProviderWithFailover() {
        List<EmailProvider> activeProviders = providerRepository
            .findActiveProvidersOrderedByPriority();
        
        for (EmailProvider config : activeProviders) {
            try {
                com.project.emailcampaign.email.provider.EmailProvider provider = 
                    getProvider(config.getType().name());
                
                if (provider.isHealthy()) {
                    log.debug("Using provider: {}", provider.getProviderName());
                    return provider;
                }
            } catch (Exception e) {
                log.warn("Provider {} not available, trying next", config.getName());
            }
        }
        
        throw new RuntimeException("No healthy provider available");
    }
}