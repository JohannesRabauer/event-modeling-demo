package com.example.demo.delivery;

import com.example.demo.eventstore.StoredEvent;

import java.util.List;

public record DeliveryDashboard(
        String warehouseAddress,
        List<String> verifiedEmails,
        List<OrderView> orders,
        List<RouteStatusView> routeStatuses,
        List<DeliveryEfficiencyView> deliveryEfficiency,
        List<MonthlySalesView> monthlySales,
        List<StoredEvent> events
) {
}
