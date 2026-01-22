package com.project.emailcampaign.service.impl;

import com.project.emailcampaign.dto.response.DashboardStatsResponse;
import com.project.emailcampaign.service.DashboardService;
import com.project.emailcampaign.enums.CampaignStatus;
import com.project.emailcampaign.enums.EmailStatus;
import com.project.emailcampaign.repository.CampaignRepository;
import com.project.emailcampaign.repository.EmailLogRepository;
import com.project.emailcampaign.repository.RecipientRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {
    
    private final CampaignRepository campaignRepository;
    private final RecipientRepository recipientRepository;
    private final EmailLogRepository emailLogRepository;
    
    @Override
    @Transactional(readOnly = true)
    public DashboardStatsResponse getOverallStats() {
        log.debug("Fetching dashboard statistics");
        
        // Count campaigns
        Long totalCampaigns = campaignRepository.count();
        Long activeCampaigns = campaignRepository.countByStatus(CampaignStatus.RUNNING);
        
        // Count recipients
        Long totalRecipients = recipientRepository.countByIsActiveTrue();
        
        // Count emails
        Long totalEmailsSent = emailLogRepository.countAll()
            .stream()
            .filter(log -> log.getStatus() == EmailStatus.SENT)
            .count();
        
        Long totalEmailsFailed = emailLogRepository.countAll()
            .stream()
            .filter(log -> log.getStatus() == EmailStatus.FAILED)
            .count();
        
        // Calculate success rate
        Long totalEmails = totalEmailsSent + totalEmailsFailed;
        Double overallSuccessRate = totalEmails > 0 
            ? (double) totalEmailsSent / totalEmails * 100 
            : 0.0;
        
        return DashboardStatsResponse.builder()
            .totalCampaigns(totalCampaigns)
            .activeCampaigns(activeCampaigns)
            .totalRecipients(totalRecipients)
            .totalEmailsSent(totalEmailsSent)
            .totalEmailsFailed(totalEmailsFailed)
            .overallSuccessRate(overallSuccessRate)
            .build();
    }
}