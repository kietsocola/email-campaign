package com.project.emailcampaign.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum CampaignStatus {
    DRAFT("Draft", "Campaign is being created"),
    SCHEDULED("Scheduled", "Campaign is scheduled for sending"),
    RUNNING("Running", "Campaign is currently sending emails"),
    PAUSED("Paused", "Campaign is temporarily paused"),
    COMPLETED("Completed", "Campaign has finished successfully"),
    FAILED("Failed", "Campaign has failed"),
    CANCELLED("Cancelled", "Campaign was cancelled");

    private final String displayName;
    private final String description;

    public boolean isEditable() {
        return this == DRAFT;
    }

    public boolean canBeSent() {
        return this == DRAFT || this == SCHEDULED;
    }

    public boolean isInProgress() {
        return this == RUNNING || this == PAUSED;
    }

    public boolean isFinished() {
        return this == COMPLETED || this == FAILED || this == CANCELLED;
    }
}