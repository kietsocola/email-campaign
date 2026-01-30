package com.project.emailcampaign.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ProviderType {
    SMTP("SMTP", "SMTP email service (Gmail, Outlook, etc.)"),
    MAILGUN("Mailgun", "Mailgun API"),
    SENDGRID("SendGrid", "SendGrid API"),
    FAKE("Fake", "Fake SMTP for testing (no actual emails sent)");

    private final String displayName;
    private final String description;

    public boolean isApiProvider() {
        return this == MAILGUN || this == SENDGRID;
    }

    public boolean isFakeProvider() {
        return this == FAKE;
    }
}
