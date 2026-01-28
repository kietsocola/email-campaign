package com.project.emailcampaign.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.time.LocalDateTime;

import com.project.emailcampaign.entity.base.SoftDeletableEntity;
import com.project.emailcampaign.enums.UserRole;

@Entity
@Table(
    name = "users",
    indexes = {
        @Index(name = "idx_users_email", columnList = "email"),
    }
)
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = "passwordHash") // Exclude sensitive data from toString
public class User extends SoftDeletableEntity {

    @Column(name = "email", nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "full_name", length = 255)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 50)
    @Builder.Default
    private UserRole role = UserRole.MANAGER;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "is_email_verified", nullable = false)
    @Builder.Default
    private Boolean isEmailVerified = false;

    @Column(name = "email_verified_at")
    private LocalDateTime emailVerifiedAt;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    @Column(name = "last_login_ip", length = 50)
    private String lastLoginIp;

    @Column(name = "reset_token", length = 255)
    private String resetToken;

    @Column(name = "reset_token_expires_at")
    private LocalDateTime resetTokenExpiresAt;

    @Transient
    public void updateLastLogin(String ipAddress) {
        this.lastLoginAt = LocalDateTime.now();
        this.lastLoginIp = ipAddress;
    }

    @Transient
    public void verifyEmail() {
        this.isEmailVerified = true;
        this.emailVerifiedAt = LocalDateTime.now();
    }

    @Transient
    public void setPasswordResetToken(String token, int expiryHours) {
        this.resetToken = token;
        this.resetTokenExpiresAt = LocalDateTime.now().plusHours(expiryHours);
    }

    @Transient
    public boolean isResetTokenValid() {
        return resetToken != null 
            && resetTokenExpiresAt != null 
            && resetTokenExpiresAt.isAfter(LocalDateTime.now());
    }

    @Transient
    public void clearResetToken() {
        this.resetToken = null;
        this.resetTokenExpiresAt = null;
    }
}