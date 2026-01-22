package com.project.emailcampaign.repository;

import com.project.emailcampaign.entity.Campaign;
import com.project.emailcampaign.enums.CampaignStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface CampaignRepository extends JpaRepository<Campaign, Long> {
    
    Page<Campaign> findByStatus(CampaignStatus status, Pageable pageable);
    
    // Find scheduled campaigns ready to send
    @Query("SELECT c FROM Campaign c WHERE " +
           "c.status = 'SCHEDULED' AND " +
           "c.scheduledAt <= :now")
    List<Campaign> findScheduledCampaignsReadyToSend(@Param("now") LocalDateTime now);
    
    // Find campaigns by created user
    Page<Campaign> findByCreatedById(Long userId, Pageable pageable);
    
    // Search by name
    @Query("SELECT c FROM Campaign c WHERE " +
           "LOWER(c.name) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    Page<Campaign> search(@Param("keyword") String keyword, Pageable pageable);
    
    // Count by status
    Long countByStatus(CampaignStatus status);
}