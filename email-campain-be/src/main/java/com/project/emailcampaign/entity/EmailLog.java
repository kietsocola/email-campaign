package com.project.emailcampaign.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;
import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.project.emailcampaign.entity.base.AuditableEntity;
import com.project.emailcampaign.enums.EmailStatus;

@Entity
@Table(
    name = "email_logs",
    indexes = {
        @Index(name = "idx_email_logs_campaign", columnList = "campaign_id"),
        @Index(name = "idx_email_logs_recipient", columnList = "recipient_id"),
        @Index(name = "idx_email_logs_recipient_email", columnList = "recipient_email"),
        @Index(name = "idx_email_logs_retry", columnList = "status, next_retry_at"),
        @Index(name = "idx_email_logs_provider", columnList = "provider_name, sent_at")
    }
)
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"campaign", "recipient", "htmlBody"})
public class EmailLog extends AuditableEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_id")
    private Recipient recipient;

    // Email snapshot
    @Column(name = "recipient_email", nullable = false, length = 255)
    private String recipientEmail;

    @Column(name = "subject", length = 500)
    private String subject;

    @Column(name = "html_body", columnDefinition = "TEXT")
    private String htmlBody;

    // Status tracking
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 50)
    @Builder.Default
    private EmailStatus status = EmailStatus.PENDING;

    // Provider info
    @Column(name = "provider_name", length = 50)
    private String providerName;

    @Column(name = "provider_message_id", length = 255)
    private String providerMessageId;

    // Retry logic
    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private Integer retryCount = 0;

    @Column(name = "max_retries", nullable = false)
    @Builder.Default
    private Integer maxRetries = 3;

    @Column(name = "next_retry_at")
    private LocalDateTime nextRetryAt;

    // Error handling
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "error_code", length = 50)
    private String errorCode;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "error_details", columnDefinition = "jsonb")
    private Map<String, Object> errorDetails;

    // Performance metrics
    @Column(name = "queue_latency_ms")
    private Integer queueLatencyMs;

    @Column(name = "send_latency_ms")
    private Integer sendLatencyMs;

    // Timestamps
    @Column(name = "queued_at")
    private LocalDateTime queuedAt;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "failed_at")
    private LocalDateTime failedAt;

    @Column(name = "bounced_at")
    private LocalDateTime bouncedAt;


    @Transient
    public void markAsQueued() {
        this.status = EmailStatus.QUEUED;
        this.queuedAt = LocalDateTime.now();
        
        if (this.getCreatedAt() != null) {
            this.queueLatencyMs = (int) java.time.Duration.between(
                this.getCreatedAt(), 
                this.queuedAt
            ).toMillis();
        }
    }

    @Transient
    public void markAsSent(String providerMessageId) {
        this.status = EmailStatus.SENT;
        this.providerMessageId = providerMessageId;
        this.sentAt = LocalDateTime.now();
        
        if (this.queuedAt != null) {
            this.sendLatencyMs = (int) java.time.Duration.between(
                this.queuedAt, 
                this.sentAt
            ).toMillis();
        }
        
        // Clear error info on success
        this.errorMessage = null;
        this.errorCode = null;
        this.errorDetails = null;
    }

    @Transient
    public void markAsFailed(String errorMessage, String errorCode) {
        this.status = EmailStatus.FAILED;
        this.errorMessage = errorMessage;
        this.errorCode = errorCode;
        this.failedAt = LocalDateTime.now();
    }

    @Transient
    public void markForRetry(String errorMessage) {
        this.status = EmailStatus.RETRYING;
        this.errorMessage = errorMessage;
        this.retryCount++;
        
        // Exponential backoff: 1min, 2min, 4min, 8min...
        int delayMinutes = (int) Math.pow(2, this.retryCount);
        this.nextRetryAt = LocalDateTime.now().plusMinutes(delayMinutes);
    }

    @Transient
    public void markAsBounced(String errorMessage) {
        this.status = EmailStatus.BOUNCED;
        this.errorMessage = errorMessage;
        this.bouncedAt = LocalDateTime.now();
    }

    @Transient
    public boolean canRetry() {
        return this.retryCount < this.maxRetries;
    }

    @Transient
    public boolean isReadyForRetry() {
        return this.status == EmailStatus.RETRYING
            && this.nextRetryAt != null
            && this.nextRetryAt.isBefore(LocalDateTime.now());
    }

    @Transient
    public Integer getTotalLatencyMs() {
        if (this.getCreatedAt() == null || this.sentAt == null) {
            return null;
        }
        return (int) java.time.Duration.between(
            this.getCreatedAt(), 
            this.sentAt
        ).toMillis();
    }
}