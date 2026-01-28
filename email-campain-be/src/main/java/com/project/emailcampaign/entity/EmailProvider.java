package com.project.emailcampaign.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import com.project.emailcampaign.entity.base.SoftDeletableEntity;
import com.project.emailcampaign.enums.ProviderType;

@Entity
@Table(
    name = "email_providers",
    uniqueConstraints = {
        @UniqueConstraint(name = "uq_providers_name", columnNames = "name")
    },
    indexes = {
        @Index(name = "idx_providers_priority", columnList = "priority, is_active")
    }
)
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"config"})
public class EmailProvider extends SoftDeletableEntity {

    @Column(name = "name", nullable = false, unique = true, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 50)
    private ProviderType type;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    // JSONB config (encrypted in application layer)
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "config", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> config;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "is_default", nullable = false)
    @Builder.Default
    private Boolean isDefault = false;

    @Column(name = "priority", nullable = false)
    @Builder.Default
    private Integer priority = 0;

    // Rate limits
    @Column(name = "rate_limit_per_minute", nullable = false)
    @Builder.Default
    private Integer rateLimitPerMinute = 100;

    @Column(name = "rate_limit_per_hour", nullable = false)
    @Builder.Default
    private Integer rateLimitPerHour = 1000;

    @Column(name = "rate_limit_per_day", nullable = false)
    @Builder.Default
    private Integer rateLimitPerDay = 10000;

    @Column(name = "daily_quota")
    private Integer dailyQuota;

    // Usage tracking
    @Column(name = "daily_sent_count", nullable = false)
    @Builder.Default
    private Integer dailySentCount = 0;

    @Column(name = "daily_reset_at", nullable = false)
    @Builder.Default
    private LocalDate dailyResetAt = LocalDate.now();

    // Health check
    @Column(name = "last_health_check_at")
    private LocalDateTime lastHealthCheckAt;

    @Column(name = "last_health_check_status", length = 50)
    private String lastHealthCheckStatus;


    @Transient
    public boolean canSend() {
        resetDailyCountIfNeeded();
        
        if (!this.isActive) {
            return false;
        }
        
        if (this.dailyQuota != null && this.dailySentCount >= this.dailyQuota) {
            return false;
        }
        
        return true;
    }

    @Transient
    public void incrementDailySentCount() {
        resetDailyCountIfNeeded();
        this.dailySentCount++;
    }

    @Transient
    private void resetDailyCountIfNeeded() {
        LocalDate today = LocalDate.now();
        if (this.dailyResetAt.isBefore(today)) {
            this.dailySentCount = 0;
            this.dailyResetAt = today;
        }
    }

    @Transient
    public void updateHealthStatus(boolean isHealthy) {
        this.lastHealthCheckAt = LocalDateTime.now();
        this.lastHealthCheckStatus = isHealthy ? "healthy" : "unhealthy";
    }

    @Transient
    public boolean isHealthy() {
        if (this.lastHealthCheckStatus == null) {
            return true; // Unknown = assume healthy
        }
        return "healthy".equals(this.lastHealthCheckStatus);
    }

    @Transient
    public Object getConfigValue(String key) {
        return this.config != null ? this.config.get(key) : null;
    }

    @Transient
    public void setConfigValue(String key, Object value) {
        if (this.config == null) {
            this.config = new java.util.HashMap<>();
        }
        this.config.put(key, value);
    }
}