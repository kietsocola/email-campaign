package com.project.emailcampaign.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardStatsResponse {
    private Long totalCampaigns;
    private Long activeCampaigns;
    private Long totalRecipients;
    private Long totalEmailsSent;
    private Long totalEmailsFailed;
    private Double overallSuccessRate;
}