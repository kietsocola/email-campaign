package com.project.emailcampaign.email.provider;

public interface EmailProvider {

    String send(EmailMessage message) throws Exception;

    String getProviderName();

    boolean isHealthy();

    int getRateLimitPerMinute();
}