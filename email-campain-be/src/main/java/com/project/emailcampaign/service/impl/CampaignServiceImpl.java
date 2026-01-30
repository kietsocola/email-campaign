package com.project.emailcampaign.service.impl;

import com.project.emailcampaign.dto.mapper.CampaignMapper;
import com.project.emailcampaign.dto.request.CreateCampaignRequest;
import com.project.emailcampaign.dto.request.UpdateCampaignRequest;
import com.project.emailcampaign.dto.response.CampaignResponse;
import com.project.emailcampaign.dto.response.PageResponse;
import com.project.emailcampaign.exception.BadRequestException;
import com.project.emailcampaign.exception.ResourceNotFoundException;
import com.project.emailcampaign.messaging.queue.CampaignMessage;
import com.project.emailcampaign.messaging.queue.EmailQueueMessage;
import com.project.emailcampaign.service.CampaignService;
import com.project.emailcampaign.entity.*;
import com.project.emailcampaign.enums.CampaignStatus;
import com.project.emailcampaign.enums.EmailStatus;
import com.project.emailcampaign.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CampaignServiceImpl implements CampaignService {
    
    private final CampaignRepository campaignRepository;
    private final EmailTemplateRepository templateRepository;
    private final RecipientRepository recipientRepository;
    private final EmailProviderRepository providerRepository;
    private final UserRepository userRepository;
    private final CampaignRecipientRepository campaignRecipientRepository;
    private final CampaignMapper campaignMapper;
    private final RabbitTemplate rabbitTemplate;
    private final EmailLogRepository emailLogRepository;
    
    @Override
    @Transactional
    public CampaignResponse createCampaign(CreateCampaignRequest request, Long userId) {
        log.info("Creating campaign: {}", request.getName());
        
        // Validate template
        EmailTemplate template = templateRepository.findById(request.getTemplateId())
            .orElseThrow(() -> new ResourceNotFoundException("EmailTemplate", "id", request.getTemplateId()));
        
        if (!template.getIsActive()) {
            throw new BadRequestException("Template is not active: " + template.getName());
        }
        
        // Get user
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        
        // Get provider (optional)
        EmailProvider provider = null;
        if (request.getPreferredProviderId() != null) {
            provider = providerRepository.findById(request.getPreferredProviderId())
                .orElseThrow(() -> new ResourceNotFoundException("EmailProvider", "id", request.getPreferredProviderId()));
        }
        
        // Create campaign
        Campaign campaign = campaignMapper.toEntity(request, template, provider);
        campaign.setCreatedBy(user);
        
        // Get recipients
        List<Recipient> recipients = getRecipients(request);
        
        if (recipients.isEmpty()) {
            throw new BadRequestException("No recipients found for campaign");
        }
        
        // Save campaign
        Campaign savedCampaign = campaignRepository.save(campaign);
        
        // Link recipients
        for (Recipient recipient : recipients) {
            CampaignRecipient cr = CampaignRecipient.fromRecipient(savedCampaign, recipient);
            campaignRecipientRepository.save(cr);
        }
        
        // Update total recipients count
        savedCampaign.setTotalRecipients(recipients.size());
        savedCampaign.setPendingCount(recipients.size());
        campaignRepository.save(savedCampaign);
        
        log.info("Campaign created successfully with ID: {}. Total recipients: {}", 
            savedCampaign.getId(), recipients.size());
        
        return campaignMapper.toResponse(savedCampaign);
    }
    
    @Override
    @Transactional(readOnly = true)
    public CampaignResponse getCampaignById(Long id) {
        log.debug("Fetching campaign by ID: {}", id);
        
        Campaign campaign = campaignRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Campaign", "id", id));
        
        return campaignMapper.toResponse(campaign);
    }
    
    @Override
    @Transactional(readOnly = true)
    public PageResponse<CampaignResponse> getAllCampaigns(Pageable pageable) {
        log.debug("Fetching all campaigns with pagination: {}", pageable);
        
        Page<Campaign> campaignPage = campaignRepository.findAll(pageable);
        
        return buildPageResponse(campaignPage);
    }
    
    @Override
    @Transactional(readOnly = true)
    public PageResponse<CampaignResponse> getCampaignsByStatus(CampaignStatus status, Pageable pageable) {
        log.debug("Fetching campaigns by status: {}", status);
        
        Page<Campaign> campaignPage = campaignRepository.findByStatus(status, pageable);
        
        return buildPageResponse(campaignPage);
    }
    
    @Override
    @Transactional(readOnly = true)
    public PageResponse<CampaignResponse> searchCampaigns(String keyword, Pageable pageable) {
        log.debug("Searching campaigns with keyword: {}", keyword);
        
        Page<Campaign> campaignPage = campaignRepository.search(keyword, pageable);
        
        return buildPageResponse(campaignPage);
    }
    
    @Override
    @Transactional
    public CampaignResponse updateCampaign(Long id, UpdateCampaignRequest request) {
        log.info("Updating campaign with ID: {}", id);
        
        Campaign campaign = campaignRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Campaign", "id", id));
        
        // Can only update if status is DRAFT
        if (!campaign.getStatus().isEditable()) {
            throw new BadRequestException(
                "Cannot update campaign with status: " + campaign.getStatus()
            );
        }
        
        // Update fields
        if (request.getName() != null) {
            campaign.setName(request.getName());
        }
        if (request.getDescription() != null) {
            campaign.setDescription(request.getDescription());
        }
        if (request.getBatchSize() != null) {
            campaign.setBatchSize(request.getBatchSize());
        }
        if (request.getRateLimitPerMinute() != null) {
            campaign.setRateLimitPerMinute(request.getRateLimitPerMinute());
        }
        if (request.getMaxRetries() != null) {
            campaign.setMaxRetries(request.getMaxRetries());
        }
        if (request.getScheduledAt() != null) {
            campaign.setScheduledAt(request.getScheduledAt());
        }
        
        Campaign updatedCampaign = campaignRepository.save(campaign);
        
        log.info("Campaign updated successfully: {}", id);
        return campaignMapper.toResponse(updatedCampaign);
    }
    
    @Override
    @Transactional
    public void deleteCampaign(Long id) {
        log.info("Deleting campaign with ID: {}", id);
        
        Campaign campaign = campaignRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Campaign", "id", id));
        
        // Can only delete if not running
        if (campaign.getStatus().isInProgress()) {
            throw new BadRequestException(
                "Cannot delete campaign with status: " + campaign.getStatus()
            );
        }
        
        // Soft delete
        campaign.softDelete();
        campaignRepository.save(campaign);
        
        log.info("Campaign soft-deleted successfully: {}", id);
    }
    
    @Override
    @Transactional
    public CampaignResponse scheduleCampaign(Long id, LocalDateTime scheduledAt) {
        log.info("Scheduling campaign ID: {} for {}", id, scheduledAt);
        
        Campaign campaign = campaignRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Campaign", "id", id));
        
        campaign.schedule(scheduledAt);
        
        Campaign updatedCampaign = campaignRepository.save(campaign);
        
        log.info("Campaign scheduled successfully: {}", id);
        return campaignMapper.toResponse(updatedCampaign);
    }
    
    @Override
    @Transactional
    public CampaignResponse sendCampaignNow(Long id) {
        log.info("Sending campaign ID: {} immediately", id);
        
        Campaign campaign = campaignRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Campaign", "id", id));
        
        // Start campaign
        campaign.start();
        campaignRepository.save(campaign);

        List<CampaignRecipient> campaignRecipients = 
            campaignRecipientRepository.findByCampaignId(id);
        
        for (CampaignRecipient cr : campaignRecipients) {
            EmailLog emailLog = createEmailLog(campaign, cr);
            emailLogRepository.save(emailLog);
        }
        
        log.info("Campaign started with {} email logs created", campaignRecipients.size());

        // Build message for queue
        CampaignMessage message = CampaignMessage.builder()
            .campaignId(campaign.getId())
            .totalRecipients(campaign.getTotalRecipients())
            .build();

        // Send message AFTER transaction commits to ensure email logs are visible
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                rabbitTemplate.convertAndSend("email_exchange", "campaign.created", message);
                log.info("Campaign message sent to queue after commit: campaignId={}", campaign.getId());
            }
        });

        log.info("Campaign send initiated successfully: {}", id);

        return campaignMapper.toResponse(campaign);
    }

    private EmailLog createEmailLog(Campaign campaign, CampaignRecipient cr) {
        // Render template with recipient data
        EmailTemplate template = campaign.getTemplate();
        
        HashMap<String, Object> variables = new HashMap<>();
        variables.put("email", cr.getRecipientEmail());
        variables.put("name", cr.getRecipientName());
        if (cr.getRecipientMetadata() != null) {
            variables.putAll(cr.getRecipientMetadata());
        }
        
        String subject = template.renderSubject(variables);
        String htmlBody = template.renderHtmlBody(variables);
        
        return EmailLog.builder()
            .campaign(campaign)
            .recipient(cr.getRecipient())
            .recipientEmail(cr.getRecipientEmail())
            .subject(subject)
            .htmlBody(htmlBody)
            .status(EmailStatus.PENDING)
            .maxRetries(campaign.getMaxRetries())
            .build();
    }
    
    @Override
    @Transactional
    public CampaignResponse pauseCampaign(Long id) {
        log.info("Pausing campaign ID: {}", id);
        
        Campaign campaign = campaignRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Campaign", "id", id));
        
        campaign.pause();
        
        Campaign updatedCampaign = campaignRepository.save(campaign);
        
        log.info("Campaign paused successfully: {}", id);
        return campaignMapper.toResponse(updatedCampaign);
    }
    
    @Override
    @Transactional
    public CampaignResponse resumeCampaign(Long id) {
        log.info("Resuming campaign ID: {}", id);
        
        Campaign campaign = campaignRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Campaign", "id", id));
        
        campaign.resume();
        
        Campaign updatedCampaign = campaignRepository.save(campaign);
        
        log.info("Campaign resumed successfully: {}", id);
        return campaignMapper.toResponse(updatedCampaign);
    }
    
    @Override
    @Transactional
    public CampaignResponse cancelCampaign(Long id) {
        log.info("Cancelling campaign ID: {}", id);
        
        Campaign campaign = campaignRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Campaign", "id", id));
        
        campaign.cancel();
        
        Campaign updatedCampaign = campaignRepository.save(campaign);
        
        log.info("Campaign cancelled successfully: {}", id);
        return campaignMapper.toResponse(updatedCampaign);
    }
    
    @Override
    @Transactional
    public void processScheduledCampaigns() {
        log.debug("Processing scheduled campaigns...");
        
        List<Campaign> campaigns = campaignRepository
            .findScheduledCampaignsReadyToSend(LocalDateTime.now());
        
        log.info("Found {} campaigns ready to send", campaigns.size());
        
        for (Campaign campaign : campaigns) {
            try {
                sendCampaignNow(campaign.getId());
            } catch (Exception e) {
                log.error("Error starting campaign {}: {}", campaign.getId(), e.getMessage(), e);
                campaign.fail();
                campaignRepository.save(campaign);
            }
        }
    }

    @Override
    @Transactional
    public int reprocessPendingEmails(Long campaignId) {
        log.info("Reprocessing pending emails for campaign ID: {}", campaignId);

        Campaign campaign = campaignRepository.findById(campaignId)
            .orElseThrow(() -> new ResourceNotFoundException("Campaign", "id", campaignId));

        // Only allow reprocess for RUNNING campaigns or campaigns with pending emails
        if (!campaign.getStatus().equals(CampaignStatus.RUNNING)) {
            // Set campaign back to RUNNING if it was stuck
            campaign.setStatus(CampaignStatus.RUNNING);
            campaign.setStartedAt(LocalDateTime.now());
            campaignRepository.save(campaign);
        }

        List<EmailLog> pendingEmails = emailLogRepository.findPendingEmailsByCampaignId(campaignId);

        if (pendingEmails.isEmpty()) {
            log.info("No pending emails found for campaign: {}", campaignId);
            return 0;
        }

        log.info("Found {} pending emails to reprocess for campaign: {}", pendingEmails.size(), campaignId);

        // Mark as QUEUED BEFORE sending to queue to prevent duplicates
        for (EmailLog emailLog : pendingEmails) {
            emailLog.setStatus(EmailStatus.QUEUED);
            emailLog.setUpdatedAt(LocalDateTime.now());
        }
        emailLogRepository.saveAll(pendingEmails);

        // Queue emails after transaction commits
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                for (EmailLog emailLog : pendingEmails) {
                    EmailQueueMessage msg = EmailQueueMessage.builder()
                        .emailLogId(emailLog.getId())
                        .campaignId(campaignId)
                        .recipientEmail(emailLog.getRecipientEmail())
                        .subject(emailLog.getSubject())
                        .htmlBody(emailLog.getHtmlBody())
                        .providerName(emailLog.getProviderName())
                        .retryCount(0)
                        .maxRetries(emailLog.getMaxRetries())
                        .enqueuedAt(LocalDateTime.now())
                        .build();

                    // Use new routing key instead of legacy "email.send"
                    rabbitTemplate.convertAndSend("email_exchange", "email.send.new", msg);
                }
                log.info("Requeued {} pending emails for campaign: {}", pendingEmails.size(), campaignId);
            }
        });

        return pendingEmails.size();
    }

    @Override
    @Transactional
    public void processStuckPendingEmails() {
        log.debug("Processing stuck pending emails...");

        // Find emails stuck in PENDING for more than 5 minutes
        LocalDateTime cutoffTime = LocalDateTime.now().minusMinutes(5);
        List<EmailLog> stuckEmails = emailLogRepository.findStuckPendingEmails(cutoffTime);

        if (stuckEmails.isEmpty()) {
            log.debug("No stuck pending emails found");
            return;
        }

        log.info("Found {} stuck pending emails to reprocess", stuckEmails.size());

        // Group by campaign
        stuckEmails.stream()
            .map(e -> e.getCampaign().getId())
            .distinct()
            .forEach(campaignId -> {
                try {
                    reprocessPendingEmails(campaignId);
                } catch (Exception e) {
                    log.error("Error reprocessing pending emails for campaign {}: {}", campaignId, e.getMessage());
                }
            });
    }

    // Helper methods
    
    private List<Recipient> getRecipients(CreateCampaignRequest request) {
        if (request.getRecipientIds() != null && !request.getRecipientIds().isEmpty()) {
            // Get by IDs
            return recipientRepository.findAllById(request.getRecipientIds());
        } else if (request.getRecipientFilter() != null) {
            // Get by filter (simplified - implement full filtering logic)
            // For now, just return all active recipients
            return recipientRepository.findAll().stream()
                .filter(Recipient::getIsActive)
                .filter(Recipient::getIsSubscribed)
                .collect(Collectors.toList());
        } else {
            throw new BadRequestException("Either recipientIds or recipientFilter must be provided");
        }
    }
    
    private PageResponse<CampaignResponse> buildPageResponse(Page<Campaign> campaignPage) {
        List<CampaignResponse> campaigns = campaignPage.getContent().stream()
            .map(campaignMapper::toResponse)
            .collect(Collectors.toList());
        
        return PageResponse.<CampaignResponse>builder()
            .content(campaigns)
            .pageNumber(campaignPage.getNumber())
            .pageSize(campaignPage.getSize())
            .totalElements(campaignPage.getTotalElements())
            .totalPages(campaignPage.getTotalPages())
            .isFirst(campaignPage.isFirst())
            .isLast(campaignPage.isLast())
            .build();
    }
}