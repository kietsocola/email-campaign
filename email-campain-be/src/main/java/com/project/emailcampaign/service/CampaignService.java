package com.project.emailcampaign.service;

import com.project.emailcampaign.dto.request.CreateCampaignRequest;
import com.project.emailcampaign.dto.request.UpdateCampaignRequest;
import com.project.emailcampaign.dto.response.CampaignResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.enums.CampaignStatus;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface CampaignService {
    
    CampaignResponse createCampaign(CreateCampaignRequest request, Long userId);
    
    CampaignResponse getCampaignById(Long id);
    
    PageResponse<CampaignResponse> getAllCampaigns(Pageable pageable);
    
    PageResponse<CampaignResponse> getCampaignsByStatus(CampaignStatus status, Pageable pageable);
    
    PageResponse<CampaignResponse> searchCampaigns(String keyword, Pageable pageable);
    
    CampaignResponse updateCampaign(Long id, UpdateCampaignRequest request);
    
    void deleteCampaign(Long id);
    
    CampaignResponse scheduleCampaign(Long id, LocalDateTime scheduledAt);
    
    CampaignResponse sendCampaignNow(Long id);
    
    CampaignResponse pauseCampaign(Long id);
    
    CampaignResponse resumeCampaign(Long id);
    
    CampaignResponse cancelCampaign(Long id);

    void processScheduledCampaigns();

    /**
     * Re-queue all pending emails for a campaign.
     * Useful when emails are stuck in PENDING state.
     */
    int reprocessPendingEmails(Long campaignId);

    /**
     * Auto-detect and reprocess stuck pending emails (older than threshold).
     */
    void processStuckPendingEmails();
}