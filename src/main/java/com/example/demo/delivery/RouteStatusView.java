package com.example.demo.delivery;

import java.time.Instant;

public record RouteStatusView(
        String orderId,
        String driverName,
        String destination,
        String currentLocation,
        String status,
        Instant lastUpdatedAt
) {
}
