package com.project.emailcampaign.email.provider;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailMessage {
    private String to;
    private String from;
    private String subject;
    private String htmlBody;
    private String plainTextBody;
}