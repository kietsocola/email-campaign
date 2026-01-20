package com.project.emailcampaign.entity;

import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;

import java.util.Map;

import com.project.emailcampaign.converter.JsonbConverter;
import com.project.emailcampaign.entity.base.BaseEntity;

@Entity
@Table(
    name = "campaign_recipients",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_campaign_recipient",
            columnNames = {"campaign_id", "recipient_id"}
        )
    },
    indexes = {
        @Index(name = "idx_campaign_recipients_campaign", columnList = "campaign_id"),
        @Index(name = "idx_campaign_recipients_recipient", columnList = "recipient_id"),
        @Index(name = "idx_campaign_recipients_email", columnList = "recipient_email")
    }
)
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"campaign", "recipient"})
public class CampaignRecipient extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "campaign_id", nullable = false)
    private Campaign campaign;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private Recipient recipient;

    // Snapshot of recipient data (for audit/history)
    @Column(name = "recipient_email", nullable = false, length = 255)
    private String recipientEmail;

    @Column(name = "recipient_name", length = 255)
    private String recipientName;

    @Convert(converter = JsonbConverter.class)
    @Column(name = "recipient_metadata", columnDefinition = "jsonb")
    private Map<String, Object> recipientMetadata;

    @Transient
    public void snapshotFromRecipient(Recipient recipient) {
        this.recipientEmail = recipient.getEmail();
        this.recipientName = recipient.getFullName();
        this.recipientMetadata = recipient.getMetadata();
    }

    public static CampaignRecipient fromRecipient(Campaign campaign, Recipient recipient) {
        CampaignRecipient cr = CampaignRecipient.builder()
            .campaign(campaign)
            .recipient(recipient)
            .recipientEmail(recipient.getEmail())
            .recipientName(recipient.getFullName())
            .recipientMetadata(recipient.getMetadata())
            .build();
        return cr;
    }
}