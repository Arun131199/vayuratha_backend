package com.vayurathaEcom.vayuecom.DTO.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Extra dashboard data. A list is empty when the staff member has no permission for that module. */
public record DashboardInsights(
        Sales sales,
        List<CountItem> attention,
        List<ProductItem> topProducts,
        List<ProductItem> lowStock,
        List<BatchItem> upcomingBatches,
        List<OrderItem> recentOrders,
        PilotSummary pilots) {

    /** key tells the dashboard which name, icon and page to show. */
    public record CountItem(String key, long count) {}

    /** null when the staff member can't see any paid module. */
    public record Sales(BigDecimal thisMonth, BigDecimal lastMonth,
                        List<String> months, List<SalesSeries> series) {}

    /** Sales and counts between two dates, both included. total is null when the staff member can't see any paid module. */
    public record Period(LocalDate from, LocalDate to, BigDecimal total, List<AmountItem> sales, List<CountItem> counts) {}

    public record AmountItem(String key, BigDecimal amount) {}

    public record SalesSeries(String key, List<BigDecimal> values) {}

    public record ProductItem(Long id, String name, String image, int stock, int sold) {}

    public record BatchItem(Long id, String type, String name, LocalDate date, int booked, int capacity) {}

    public record OrderItem(Long id, String orderId, String customer, BigDecimal amount, String status,
                            String paymentType, LocalDateTime orderedAt) {}

    public record PilotSummary(long approved, long online, long onJob) {}
}
