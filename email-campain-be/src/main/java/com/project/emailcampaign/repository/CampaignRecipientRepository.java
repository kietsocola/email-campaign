package com.project.emailcampaign.repository;

import com.project.emailcampaign.entity.CampaignRecipient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CampaignRecipientRepository extends JpaRepository<CampaignRecipient, Long> {
    
    List<CampaignRecipient> findByCampaignId(Long campaignId);
    
    @Query("SELECT cr FROM CampaignRecipient cr WHERE cr.campaign.id = :campaignId")
    List<CampaignRecipient> findAllByCampaignId(@Param("campaignId") Long campaignId);
    
    Long countByCampaignId(Long campaignId);
    
    Boolean existsByCampaignIdAndRecipientId(Long campaignId, Long recipientId);
}