package com.project.emailcampaign.service;

import com.project.emailcampaign.repository.CampaignRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service for updating campaign statistics.
 *
 * This service is separate from EmailSenderWorker to ensure
 * @Transactional works correctly (Spring AOP proxy limitation).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CampaignStatsService {

    private final CampaignRepository campaignRepository;

    /**
     * Update campaign sent count atomically.
     * Also checks if campaign is complete.
     */
    @Transactional
    public void incrementSentCount(Long campaignId) {
        try {
            campaignRepository.incrementSentCount(campaignId);
            campaignRepository.markAsCompletedIfDone(campaignId);
            log.debug("Incremented sent count for campaign {}", campaignId);
        } catch (Exception e) {
            log.error("Failed to increment sent count for campaign {}: {}", campaignId, e.getMessage());
        }
    }

    /**
     * Update campaign failed count atomically.
     * Also checks if campaign is complete.
     */
    @Transactional
    public void incrementFailedCount(Long campaignId) {
        try {
            campaignRepository.incrementFailedCount(campaignId);
            campaignRepository.markAsCompletedIfDone(campaignId);
            log.debug("Incremented failed count for campaign {}", campaignId);
        } catch (Exception e) {
            log.error("Failed to increment failed count for campaign {}: {}", campaignId, e.getMessage());
        }
    }
}
