package com.project.emailcampaign.enums;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum EmailStatus {
    PENDING("Pending", "Email created but not queued yet"),
    QUEUED("Queued", "Email in queue, waiting for worker"),
    SENT("Sent", "Email sent successfully"),
    FAILED("Failed", "Email failed permanently (no retry)"),
    RETRYING("Retrying", "Email failed but will retry"),
    BOUNCED("Bounced", "Email bounced by recipient server");

    private final String displayName;
    private final String description;

    public boolean isFinalState() {
        return this == SENT || this == FAILED || this == BOUNCED;
    }

    public boolean needsRetry() {
        return this == RETRYING;
    }

    public boolean isPending() {
        return this == PENDING || this == QUEUED;
    }
}