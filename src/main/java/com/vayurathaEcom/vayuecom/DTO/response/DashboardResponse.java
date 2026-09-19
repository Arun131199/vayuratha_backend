package com.vayurathaEcom.vayuecom.DTO.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class DashboardResponse {
    private long activeBookings;
    private long totalUsers;
    private long coursesEnrolledTotal;
    private long studentsTrainedTotal;
    private List<MonthlyCount> coursesEnrolledMonthly;
    private List<MonthlyCount> studentsTrainedMonthly;
    private Map<String, Long> bookingStatusBreakdown;
    private List<Object> recentBookings;
    private List<Object> recentEnquiries;

    @Data
    @Builder
    @AllArgsConstructor
    @NoArgsConstructor
    public static class MonthlyCount {
        private String month;
        private long count;
    }
}