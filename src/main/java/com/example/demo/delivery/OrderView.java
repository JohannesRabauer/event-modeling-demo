package com.example.demo.delivery;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderView(
        String orderId,
        String customerEmail,
        String customerName,
        String warehouseAddress,
        List<OrderItemView> items,
        BigDecimal total,
        boolean finalized,
        String shippingAddress,
        String areaCode,
        String driverName,
        String currentLocation,
        String routeStatus,
        Instant startedAt,
        Instant finalizedAt,
        Instant routeStartedAt,
        Instant arrivedAt,
        Instant lastRouteUpdateAt
) {
}
