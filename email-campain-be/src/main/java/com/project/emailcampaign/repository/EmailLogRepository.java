package com.project.emailcampaign.repository;

import com.project.emailcampaign.entity.EmailLog;
import com.project.emailcampaign.enums.EmailStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface EmailLogRepository extends JpaRepository<EmailLog, Long> {

    Page<EmailLog> findByCampaignId(Long campaignId, Pageable pageable);

    Page<EmailLog> findByStatus(EmailStatus status, Pageable pageable);

    Page<EmailLog> findByCampaignIdAndStatus(Long campaignId, EmailStatus status, Pageable pageable);

    // Find emails ready for retry
    @Query("SELECT e FROM EmailLog e WHERE " +
            "e.status = 'RETRYING' AND " +
            "e.nextRetryAt <= :now")
    List<EmailLog> findEmailsReadyForRetry(@Param("now") LocalDateTime now);

    // Statistics
    Long countByCampaignIdAndStatus(Long campaignId, EmailStatus status);

    @Query("SELECT COUNT(e) FROM EmailLog e WHERE e.campaign.id = :campaignId")
    Long countByCampaignId(@Param("campaignId") Long campaignId);

    @Query("SELECT e FROM EmailLog e")
    List<EmailLog> countAll();

    Slice<EmailLog> findSliceByCampaignIdAndStatus(
            Long campaignId,
            EmailStatus status,
            Pageable pageable);

    // Find stuck pending emails (pending for more than X minutes)
    @Query("SELECT e FROM EmailLog e WHERE " +
            "e.status = 'PENDING' AND " +
            "e.createdAt <= :cutoffTime")
    List<EmailLog> findStuckPendingEmails(@Param("cutoffTime") LocalDateTime cutoffTime);

    // Find stuck pending emails by campaign
    @Query("SELECT e FROM EmailLog e WHERE " +
            "e.campaign.id = :campaignId AND " +
            "e.status = 'PENDING'")
    List<EmailLog> findPendingEmailsByCampaignId(@Param("campaignId") Long campaignId);

    // Count by status
    Long countByStatus(EmailStatus status);
}