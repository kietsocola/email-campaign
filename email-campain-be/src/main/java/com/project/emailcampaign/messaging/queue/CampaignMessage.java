package com.project.emailcampaign.messaging.queue;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CampaignMessage {
    private Long campaignId;
    private Integer totalRecipients;
}
