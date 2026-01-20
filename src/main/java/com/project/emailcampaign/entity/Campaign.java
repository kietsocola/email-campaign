package com.project.emailcampaign.entity;

import com.project.emailcampaign.converter.JsonbConverter;
import com.project.emailcampaign.entity.base.SoftDeletableEntity;
import com.project.emailcampaign.enums.CampaignStatus;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Campaign entity for bulk email campaigns
 */
@Entity
@Table(
    name = "campaigns"
)
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"template", "createdBy", "updatedBy", "preferredProvider"})
public class Campaign extends SoftDeletableEntity {

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "template_id", nullable = false)
    private EmailTemplate template;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private CampaignStatus status = CampaignStatus.DRAFT;

    // Scheduling
    @Column(name = "scheduled_at")
    private LocalDateTime scheduledAt;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "paused_at")
    private LocalDateTime pausedAt;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    // Statistics (denormalized)
    @Column(name = "total_recipients", nullable = false)
    @Builder.Default
    private Integer totalRecipients = 0;

    @Column(name = "sent_count", nullable = false)
    @Builder.Default
    private Integer sentCount = 0;

    @Column(name = "failed_count", nullable = false)
    @Builder.Default
    private Integer failedCount = 0;

    @Column(name = "pending_count", nullable = false)
    @Builder.Default
    private Integer pendingCount = 0;

    @Column(name = "bounced_count", nullable = false)
    @Builder.Default
    private Integer bouncedCount = 0;

    // Configuration
    @Column(name = "batch_size", nullable = false)
    @Builder.Default
    private Integer batchSize = 50;

    @Column(name = "rate_limit_per_minute", nullable = false)
    @Builder.Default
    private Integer rateLimitPerMinute = 100;

    @Column(name = "max_retries", nullable = false)
    @Builder.Default
    private Integer maxRetries = 3;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "preferred_provider_id")
    private EmailProvider preferredProvider;

    // Recipient filter (JSONB)
    @Convert(converter = JsonbConverter.class)
    @Column(name = "recipient_filter", columnDefinition = "jsonb")
    private Map<String, Object> recipientFilter; // Example: {"tags": ["customer"], "metadata.city": "NYC"}

    // Business methods

    @Transient
    public void start() {
        if (!this.status.canBeSent()) {
            throw new IllegalStateException(
                "Campaign must be DRAFT or SCHEDULED to start. Current status: " + this.status
            );
        }
        this.status = CampaignStatus.RUNNING;
        this.startedAt = LocalDateTime.now();
    }

    @Transient
    public void complete() {
        this.status = CampaignStatus.COMPLETED;
        this.completedAt = LocalDateTime.now();
    }

    @Transient
    public void fail() {
        this.status = CampaignStatus.FAILED;
        this.completedAt = LocalDateTime.now();
    }

    @Transient
    public void pause() {
        if (this.status != CampaignStatus.RUNNING) {
            throw new IllegalStateException("Only RUNNING campaigns can be paused");
        }
        this.status = CampaignStatus.PAUSED;
        this.pausedAt = LocalDateTime.now();
    }

    @Transient
    public void resume() {
        if (this.status != CampaignStatus.PAUSED) {
            throw new IllegalStateException("Only PAUSED campaigns can be resumed");
        }
        this.status = CampaignStatus.RUNNING;
        this.pausedAt = null;
    }

    @Transient
    public void cancel() {
        if (this.status.isFinished()) {
            throw new IllegalStateException("Cannot cancel finished campaign");
        }
        this.status = CampaignStatus.CANCELLED;
        this.cancelledAt = LocalDateTime.now();
    }

    @Transient
    public void schedule(LocalDateTime scheduledAt) {
        if (this.status != CampaignStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT campaigns can be scheduled");
        }
        if (scheduledAt.isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException("Scheduled time must be in the future");
        }
        this.status = CampaignStatus.SCHEDULED;
        this.scheduledAt = scheduledAt;
    }

    @Transient
    public boolean isReadyToSend() {
        return this.status == CampaignStatus.SCHEDULED
            && this.scheduledAt != null
            && this.scheduledAt.isBefore(LocalDateTime.now());
    }

    @Transient
    public void incrementSentCount() {
        this.sentCount++;
        this.pendingCount = Math.max(0, this.pendingCount - 1);
    }

    @Transient
    public void incrementFailedCount() {
        this.failedCount++;
        this.pendingCount = Math.max(0, this.pendingCount - 1);
    }

    @Transient
    public void incrementBouncedCount() {
        this.bouncedCount++;
        this.pendingCount = Math.max(0, this.pendingCount - 1);
    }

    @Transient
    public double getSuccessRate() {
        if (this.totalRecipients == 0) {
            return 0.0;
        }
        return (double) this.sentCount / this.totalRecipients * 100.0;
    }

    @Transient
    public double getCompletionPercentage() {
        if (this.totalRecipients == 0) {
            return 0.0;
        }
        int processed = this.sentCount + this.failedCount + this.bouncedCount;
        return (double) processed / this.totalRecipients * 100.0;
    }

    @Transient
    public boolean isFinished() {
        return this.status.isFinished() || this.pendingCount == 0;
    }
}