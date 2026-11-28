package com.dukaanvoice.service;

import com.dukaanvoice.dto.DailyBusinessSummaryResponse;
import com.dukaanvoice.dto.DashboardStatsResponse;

import java.time.LocalDate;

public interface DashboardService {
    DashboardStatsResponse getDashboardStats();
    DailyBusinessSummaryResponse getDailyBusinessSummary(LocalDate date);
}
