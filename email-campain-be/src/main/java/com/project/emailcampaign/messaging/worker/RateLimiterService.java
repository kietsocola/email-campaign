package com.project.emailcampaign.messaging.worker;


import com.project.emailcampaign.entity.Campaign;
import com.project.emailcampaign.repository.CampaignRepository;
import com.google.common.util.concurrent.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class RateLimiterService {
    
    private final CampaignRepository campaignRepository;
    private final Map<Long, RateLimiter> rateLimiters = new ConcurrentHashMap<>();
    
    /**
     * Acquire permit for campaign (blocks until permit available)
     */
    public void acquire(Long campaignId) {
        RateLimiter rateLimiter = getRateLimiter(campaignId);
        rateLimiter.acquire();
    }
    
    /**
     * Try to acquire permit without blocking
     */
    public boolean tryAcquire(Long campaignId) {
        RateLimiter rateLimiter = getRateLimiter(campaignId);
        return rateLimiter.tryAcquire();
    }
    
    /**
     * Get or create rate limiter for campaign
     */
    private RateLimiter getRateLimiter(Long campaignId) {
        return rateLimiters.computeIfAbsent(campaignId, id -> {
            Campaign campaign = campaignRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Campaign not found: " + id));
            
            // Convert emails per minute to permits per second
            double permitsPerSecond = campaign.getRateLimitPerMinute() / 60.0;
            
            log.debug("Created rate limiter for campaign {} with {} permits/second", 
                id, permitsPerSecond);
            
            return RateLimiter.create(permitsPerSecond);
        });
    }
    
    /**
     * Remove rate limiter when campaign completes
     */
    public void removeRateLimiter(Long campaignId) {
        rateLimiters.remove(campaignId);
        log.debug("Removed rate limiter for campaign {}", campaignId);
    }
}