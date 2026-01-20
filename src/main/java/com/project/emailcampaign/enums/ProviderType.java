package com.project.emailcampaign.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ProviderType {
    SMTP("SMTP", "SMTP email service (Gmail, Outlook, etc.)"),
    MAILGUN("Mailgun", "Mailgun API"),
    SENDGRID("SendGrid", "SendGrid API");

    private final String displayName;
    private final String description;

    public boolean isApiProvider() {
        return this == MAILGUN || this == SENDGRID;
    }
}