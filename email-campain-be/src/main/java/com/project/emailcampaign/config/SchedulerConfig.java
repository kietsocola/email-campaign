package com.project.emailcampaign.config;

import com.project.emailcampaign.service.CampaignService;
import com.project.emailcampaign.service.EmailLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class SchedulerConfig {
    
    private final CampaignService campaignService;
    private final EmailLogService emailLogService;
    
    /**
     * Check for scheduled campaigns every minute
     */
    @Scheduled(fixedRate = 60000) // 1 minute
    public void processScheduledCampaigns() {
        log.debug("Running scheduled campaign processor");
        try {
            campaignService.processScheduledCampaigns();
        } catch (Exception e) {
            log.error("Error processing scheduled campaigns", e);
        }
    }
    
    /**
     * Process retry queue every minute
     */
    @Scheduled(fixedRate = 60000) // 1 minute
    public void processRetryQueue() {
        log.debug("Running retry queue processor");
        try {
            emailLogService.processRetryQueue();
        } catch (Exception e) {
            log.error("Error processing retry queue", e);
        }
    }

    /**
     * Auto-detect and reprocess stuck pending emails every 5 minutes
     */
    @Scheduled(fixedRate = 300000) // 5 minutes
    public void processStuckPendingEmails() {
        log.debug("Running stuck pending emails processor");
        try {
            campaignService.processStuckPendingEmails();
        } catch (Exception e) {
            log.error("Error processing stuck pending emails", e);
        }
    }
}