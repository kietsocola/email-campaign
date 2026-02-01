package com.project.emailcampaign.controller;

import com.project.emailcampaign.dto.response.ApiResponse;
import com.project.emailcampaign.email.provider.FakeSmtpEmailProvider;
import com.project.emailcampaign.entity.*;
import com.project.emailcampaign.enums.CampaignStatus;
import com.project.emailcampaign.enums.EmailStatus;
import com.project.emailcampaign.messaging.queue.CampaignMessage;
import com.project.emailcampaign.messaging.queue.EmailQueueMessage;
import com.project.emailcampaign.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/**
 * Test Controller for creating test campaigns and simulating scenarios.
 *
 * WARNING: This controller is for TESTING purposes only.
 * Should be disabled in production.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/test")
@RequiredArgsConstructor
public class TestController {

    private final CampaignRepository campaignRepository;
    private final EmailTemplateRepository templateRepository;
    private final RecipientRepository recipientRepository;
    private final CampaignRecipientRepository campaignRecipientRepository;
    private final EmailLogRepository emailLogRepository;
    private final RabbitTemplate rabbitTemplate;
    private final FakeSmtpEmailProvider fakeSmtpProvider;

    @Value("${rabbitmq.exchanges.email}")
    private String emailExchange;

    /**
     * Create a test campaign with N recipients.
     */
    @PostMapping("/campaign/create")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> createTestCampaign(
            @RequestParam(defaultValue = "100") int recipientCount,
            @RequestParam(defaultValue = "Test Campaign") String name,
            @RequestParam(defaultValue = "3000") int rateLimitPerMinute,
            @RequestParam(defaultValue = "3") int maxRetries) {

        log.info("Creating test campaign with {} recipients", recipientCount);

        // Get or create test template
        EmailTemplate template = getOrCreateTestTemplate();

        // Create campaign
        Campaign campaign = Campaign.builder()
                .name(name + " - " + LocalDateTime.now())
                .description("Test campaign with " + recipientCount + " recipients")
                .template(template)
                .status(CampaignStatus.DRAFT)
                .totalRecipients(recipientCount)
                .sentCount(0)
                .failedCount(0)
                .pendingCount(recipientCount)
                .batchSize(100)
                .rateLimitPerMinute(rateLimitPerMinute)
                .maxRetries(maxRetries)
                .build();

        campaign = campaignRepository.save(campaign);

        // Create test recipients and email logs
        List<Recipient> recipients = createTestRecipients(recipientCount);
        createEmailLogs(campaign, recipients, template);

        Map<String, Object> result = new HashMap<>();
        result.put("campaignId", campaign.getId());
        result.put("campaignName", campaign.getName());
        result.put("recipientCount", recipientCount);
        result.put("status", campaign.getStatus());

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Start a campaign (trigger fanout).
     */
    @PostMapping("/campaign/{campaignId}/start")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> startCampaign(
            @PathVariable Long campaignId) {

        Campaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new RuntimeException("Campaign not found"));

        // Update status
        campaign.setStatus(CampaignStatus.RUNNING);
        campaign.setStartedAt(LocalDateTime.now());
        campaignRepository.save(campaign);

        // Send to fanout queue AFTER transaction commits
        // This ensures email logs are visible to FanoutWorker
        CampaignMessage message = CampaignMessage.builder()
                .campaignId(campaign.getId())
                .totalRecipients(campaign.getTotalRecipients())
                .build();

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                rabbitTemplate.convertAndSend(emailExchange, "campaign.created", message);
                log.info("Campaign message sent to queue after commit: campaignId={}", campaignId);
            }
        });

        log.info("Started campaign {} with {} recipients", campaignId, campaign.getTotalRecipients());

        Map<String, Object> result = new HashMap<>();
        result.put("campaignId", campaignId);
        result.put("status", "RUNNING");
        result.put("message", "Campaign started, fanout triggered");

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Create and immediately start a test campaign.
     */
    @PostMapping("/campaign/quick-start")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> quickStartCampaign(
            @RequestParam(defaultValue = "100") int recipientCount,
            @RequestParam(defaultValue = "Quick Test") String name,
            @RequestParam(defaultValue = "3000") int rateLimitPerMinute) {

        // Create campaign
        var createResponse = createTestCampaign(recipientCount, name, rateLimitPerMinute, 3);
        Long campaignId = (Long) createResponse.getBody().getData().get("campaignId");

        // Start it
        return startCampaign(campaignId);
    }

    /**
     * Configure fake SMTP failure rates for testing.
     */
    @PostMapping("/config/fake-smtp")
    public ResponseEntity<ApiResponse<Map<String, Object>>> configureFakeSmtp(
            @RequestParam(defaultValue = "0.0") double failureRate,
            @RequestParam(defaultValue = "0.0") double rateLimitFailureRate,
            @RequestParam(defaultValue = "0.0") double permanentFailureRate,
            @RequestParam(defaultValue = "50") int delayMs) {

        // Note: These would need to be made configurable in FakeSmtpEmailProvider
        // For now, return the requested config
        Map<String, Object> config = new HashMap<>();
        config.put("failureRate", failureRate);
        config.put("rateLimitFailureRate", rateLimitFailureRate);
        config.put("permanentFailureRate", permanentFailureRate);
        config.put("delayMs", delayMs);
        config.put("message", "Configuration would be applied (requires restart or dynamic config)");

        return ResponseEntity.ok(ApiResponse.success(config));
    }

    /**
     * Get test statistics.
     */
    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getTestStats() {
        Map<String, Object> stats = new HashMap<>();

        // Fake SMTP stats
        stats.put("fakeSmtp", Map.of(
                "sentCount", fakeSmtpProvider.getSentCount(),
                "failedCount", fakeSmtpProvider.getFailedCount(),
                "isHealthy", fakeSmtpProvider.isHealthy()));

        // Campaign counts by status
        stats.put("campaigns", Map.of(
                "total", campaignRepository.count(),
                "running", campaignRepository.countByStatus(CampaignStatus.RUNNING),
                "completed", campaignRepository.countByStatus(CampaignStatus.COMPLETED),
                "failed", campaignRepository.countByStatus(CampaignStatus.FAILED)));

        // Email log counts by status
        stats.put("emailLogs", Map.of(
                "pending", emailLogRepository.countByStatus(EmailStatus.PENDING),
                "sent", emailLogRepository.countByStatus(EmailStatus.SENT),
                "failed", emailLogRepository.countByStatus(EmailStatus.FAILED),
                "retrying", emailLogRepository.countByStatus(EmailStatus.RETRYING)));

        return ResponseEntity.ok(ApiResponse.success(stats));
    }

    /**
     * Reset fake SMTP stats.
     */
    @PostMapping("/reset/fake-smtp")
    public ResponseEntity<ApiResponse<String>> resetFakeSmtpStats() {
        fakeSmtpProvider.clearStats();
        return ResponseEntity.ok(ApiResponse.success("Fake SMTP stats cleared"));
    }

    /**
     * Clean up test data.
     */
    @DeleteMapping("/cleanup")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> cleanupTestData(
            @RequestParam(defaultValue = "false") boolean deleteAll) {

        int emailLogsDeleted = 0;
        int campaignsDeleted = 0;

        if (deleteAll) {
            // Delete all test data
            emailLogsDeleted = (int) emailLogRepository.count();
            emailLogRepository.deleteAll();

            campaignsDeleted = (int) campaignRepository.count();
            campaignRepository.deleteAll();
        } else {
            // Only delete completed/failed campaigns older than 1 hour
            // This is a simplified version
            log.info("Cleanup skipped - use deleteAll=true to force cleanup");
        }

        Map<String, Object> result = new HashMap<>();
        result.put("emailLogsDeleted", emailLogsDeleted);
        result.put("campaignsDeleted", campaignsDeleted);

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Stress test - create multiple campaigns simultaneously.
     */
    @PostMapping("/stress-test")
    public ResponseEntity<ApiResponse<Map<String, Object>>> stressTest(
            @RequestParam(defaultValue = "5") int campaignCount,
            @RequestParam(defaultValue = "100") int recipientsPerCampaign) {

        List<Long> campaignIds = new ArrayList<>();

        for (int i = 0; i < campaignCount; i++) {
            var response = quickStartCampaign(
                    recipientsPerCampaign,
                    "Stress Test #" + (i + 1),
                    3000);
            Long campaignId = (Long) response.getBody().getData().get("campaignId");
            campaignIds.add(campaignId);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("campaignCount", campaignCount);
        result.put("recipientsPerCampaign", recipientsPerCampaign);
        result.put("totalEmails", campaignCount * recipientsPerCampaign);
        result.put("campaignIds", campaignIds);

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Re-process pending emails for a campaign.
     * Use this if emails are stuck in PENDING status.
     */
    @PostMapping("/campaign/{campaignId}/reprocess-pending")
    @Transactional
    public ResponseEntity<ApiResponse<Map<String, Object>>> reprocessPending(
            @PathVariable Long campaignId) {

        List<EmailLog> pendingEmails = emailLogRepository.findPendingEmailsByCampaignId(campaignId);

        log.info("Found {} pending emails for campaign {}", pendingEmails.size(), campaignId);

        int queued = 0;
        for (EmailLog emailLog : pendingEmails) {
            EmailQueueMessage msg = EmailQueueMessage.builder()
                    .emailLogId(emailLog.getId())
                    .campaignId(campaignId)
                    .recipientEmail(emailLog.getRecipientEmail())
                    .subject(emailLog.getSubject())
                    .htmlBody(emailLog.getHtmlBody())
                    .retryCount(0)
                    .maxRetries(3)
                    .enqueuedAt(LocalDateTime.now())
                    .build();

            rabbitTemplate.convertAndSend(emailExchange, "email.send.new", msg);
            queued++;

            // Log progress every 1000
            if (queued % 1000 == 0) {
                log.info("Queued {} emails for reprocessing", queued);
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("campaignId", campaignId);
        result.put("pendingCount", pendingEmails.size());
        result.put("queuedForReprocessing", queued);

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    /**
     * Get detailed campaign status including email counts by status.
     */
    @GetMapping("/campaign/{campaignId}/status")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCampaignStatus(
            @PathVariable Long campaignId) {

        Campaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new RuntimeException("Campaign not found"));

        Map<String, Object> result = new HashMap<>();
        result.put("campaignId", campaignId);
        result.put("campaignName", campaign.getName());
        result.put("campaignStatus", campaign.getStatus());
        result.put("totalRecipients", campaign.getTotalRecipients());
        result.put("rateLimitPerMinute", campaign.getRateLimitPerMinute());

        // Count by status
        result.put("pendingCount", emailLogRepository.countByCampaignIdAndStatus(campaignId, EmailStatus.PENDING));
        result.put("sentCount", emailLogRepository.countByCampaignIdAndStatus(campaignId, EmailStatus.SENT));
        result.put("failedCount", emailLogRepository.countByCampaignIdAndStatus(campaignId, EmailStatus.FAILED));
        result.put("retryingCount", emailLogRepository.countByCampaignIdAndStatus(campaignId, EmailStatus.RETRYING));

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    // ==================== Helper Methods ====================

    private EmailTemplate getOrCreateTestTemplate() {
        return templateRepository.findByName("Test Template")
                .orElseGet(() -> {
                    EmailTemplate template = EmailTemplate.builder()
                            .name("Test Template")
                            .description("Auto-generated test template")
                            .subject("Test Email - {{recipientName}}")
                            .htmlBody("<html><body><h1>Hello {{recipientName}}</h1><p>This is a test email from campaign {{campaignName}}.</p><p>Sent at: {{timestamp}}</p></body></html>")
                            .plainTextBody("Hello {{recipientName}}, This is a test email.")
                            .variables(List.of(
                                "recipientName",
                                "campaignName",
                                "timestamp"
                            ))
                            .isActive(true)
                            .version(1)
                            .build();
                    return templateRepository.save(template);
                });
    }

    private List<Recipient> createTestRecipients(int count) {
        String batchId = UUID.randomUUID().toString().substring(0, 8);

        // 1. Generate all emails first (no DB query)
        List<String> emails = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            emails.add(String.format("test-%s-%05d@example.com", batchId, i));
        }

        // 2. Batch check existing emails (1 query instead of N)
        Set<String> existingEmails = recipientRepository.findExistingEmails(emails);
        log.info("Found {} existing emails out of {}", existingEmails.size(), count);

        // 3. Create only new recipients in memory
        List<Recipient> newRecipients = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String email = emails.get(i);
            if (!existingEmails.contains(email)) {
                newRecipients.add(Recipient.builder()
                        .email(email)
                        .fullName("Test User " + i)
                        .isActive(true)
                        .isSubscribed(true)
                        .bounceCount(0)
                        .tags(List.of("test", "batch-" + batchId))
                        .metadata(Map.of("testBatch", batchId))
                        .build());
            }
        }

        // 4. Bulk insert new recipients (batch insert with SEQUENCE)
        if (!newRecipients.isEmpty()) {
            recipientRepository.saveAll(newRecipients);
            log.info("Bulk inserted {} new recipients", newRecipients.size());
        }

        // 5. Fetch all recipients by email (1 query)
        return recipientRepository.findByEmailIn(emails);
    }

    private void createEmailLogs(Campaign campaign, List<Recipient> recipients, EmailTemplate template) {
        String timestamp = LocalDateTime.now().toString();

        // 1. Batch create CampaignRecipients in memory
        List<CampaignRecipient> campaignRecipients = new ArrayList<>(recipients.size());
        for (Recipient recipient : recipients) {
            campaignRecipients.add(CampaignRecipient.builder()
                    .campaign(campaign)
                    .recipient(recipient)
                    .recipientEmail(recipient.getEmail())
                    .recipientName(recipient.getFullName())
                    .build());
        }

        // 2. Bulk insert CampaignRecipients (batch insert)
        campaignRecipientRepository.saveAll(campaignRecipients);
        log.info("Bulk inserted {} campaign recipients", campaignRecipients.size());

        // 3. Batch create EmailLogs in memory
        List<EmailLog> emailLogs = new ArrayList<>(recipients.size());
        for (Recipient recipient : recipients) {
            String recipientName = recipient.getFullName() != null ? recipient.getFullName() : "User";

            String subject = template.getSubject()
                    .replace("{{recipientName}}", recipientName);

            String htmlBody = template.getHtmlBody()
                    .replace("{{recipientName}}", recipientName)
                    .replace("{{campaignName}}", campaign.getName())
                    .replace("{{timestamp}}", timestamp);

            emailLogs.add(EmailLog.builder()
                    .campaign(campaign)
                    .recipient(recipient)
                    .recipientEmail(recipient.getEmail())
                    .subject(subject)
                    .htmlBody(htmlBody)
                    .status(EmailStatus.PENDING)
                    .retryCount(0)
                    .maxRetries(campaign.getMaxRetries())
                    .build());
        }

        // 4. Bulk insert EmailLogs (batch insert)
        emailLogRepository.saveAll(emailLogs);
        log.info("Bulk inserted {} email logs for campaign {}", emailLogs.size(), campaign.getId());
    }
}
