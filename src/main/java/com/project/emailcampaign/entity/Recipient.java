package com.project.emailcampaign.entity;

import io.hypersistence.utils.hibernate.type.array.ListArrayType;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.Type;

import com.project.emailcampaign.converter.JsonbConverter;
import com.project.emailcampaign.entity.base.SoftDeletableEntity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Entity
@Table(
    name = "recipients",
    indexes = {
        @Index(name = "idx_recipients_email_unique", columnList = "email", unique = true),
        @Index(name = "idx_recipients_tags", columnList = "tags"),
    }
)
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"createdBy", "createdBy"})
public class Recipient extends SoftDeletableEntity {

    @Column(name = "email", nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "full_name", length = 255)
    private String fullName;

    @Column(name = "phone", length = 50)
    private String phone;

    @Column(name = "company", length = 255)
    private String company;

    // PostgreSQL array type using hibernate-types
    @Type(ListArrayType.class)
    @Column(name = "tags", columnDefinition = "varchar(100)[]")
    @Builder.Default
    private List<String> tags = new ArrayList<>();

    // JSONB for dynamic metadata
    @Convert(converter = JsonbConverter.class)
    @Column(name = "metadata", columnDefinition = "jsonb")
    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "is_subscribed", nullable = false)
    @Builder.Default
    private Boolean isSubscribed = true;

    @Column(name = "unsubscribed_at")
    private LocalDateTime unsubscribedAt;

    @Column(name = "bounce_count", nullable = false)
    @Builder.Default
    private Integer bounceCount = 0;

    @Column(name = "last_bounce_at")
    private LocalDateTime lastBounceAt;

    @Transient
    public void addTag(String tag) {
        if (this.tags == null) {
            this.tags = new ArrayList<>();
        }
        if (!this.tags.contains(tag)) {
            this.tags.add(tag);
        }
    }

    @Transient
    public void removeTag(String tag) {
        if (this.tags != null) {
            this.tags.remove(tag);
        }
    }

    @Transient
    public boolean hasTag(String tag) {
        return this.tags != null && this.tags.contains(tag);
    }

    @Transient
    public void unsubscribe() {
        this.isSubscribed = false;
        this.unsubscribedAt = LocalDateTime.now();
    }

    @Transient
    public void resubscribe() {
        this.isSubscribed = true;
        this.unsubscribedAt = null;
    }

    @Transient
    public void incrementBounceCount() {
        this.bounceCount++;
        this.lastBounceAt = LocalDateTime.now();
        
        // Auto-unsubscribe after 3 hard bounces
        if (this.bounceCount >= 3) {
            this.isActive = false;
        }
    }

    @Transient
    public void setMetadataField(String key, Object value) {
        if (this.metadata == null) {
            this.metadata = new HashMap<>();
        }
        this.metadata.put(key, value);
    }

    @Transient
    public Object getMetadataField(String key) {
        return this.metadata != null ? this.metadata.get(key) : null;
    }
}