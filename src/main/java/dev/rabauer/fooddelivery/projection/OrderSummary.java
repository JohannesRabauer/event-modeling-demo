package dev.rabauer.fooddelivery.projection;

import dev.rabauer.fooddelivery.domain.order.OrderStatus;

import java.time.Instant;
import java.util.UUID;

public record OrderSummary(
        UUID orderId,
        String customerName,
        String deliveryAddress,
        OrderStatus status,
        String courierId,
        String courierName,
        Instant placedAt,
        Instant preparationStartedAt,
        Instant pickedUpAt,
        Instant deliveredAt,
        int itemCount,
        String itemsSummary,
        String lastEventType,
        Instant lastUpdatedAt
) {
}
