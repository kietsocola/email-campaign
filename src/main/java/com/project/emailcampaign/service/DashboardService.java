package com.project.emailcampaign.service;

import com.project.emailcampaign.dto.response.DashboardStatsResponse;

public interface DashboardService {
    DashboardStatsResponse getOverallStats();
}