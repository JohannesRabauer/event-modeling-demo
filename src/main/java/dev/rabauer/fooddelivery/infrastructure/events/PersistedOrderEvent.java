package dev.rabauer.fooddelivery.infrastructure.events;

import dev.rabauer.fooddelivery.domain.order.OrderEvent;

import java.time.Instant;
import java.util.UUID;

public record PersistedOrderEvent(
        UUID eventId,
        UUID aggregateId,
        int sequenceNumber,
        String eventType,
        Instant occurredAt,
        String payload,
        OrderEvent event
) {
}
