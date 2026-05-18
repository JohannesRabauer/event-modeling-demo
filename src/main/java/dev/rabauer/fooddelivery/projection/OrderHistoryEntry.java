package dev.rabauer.fooddelivery.projection;

import java.time.Instant;
import java.util.UUID;

public record OrderHistoryEntry(
        UUID eventId,
        UUID orderId,
        int sequenceNumber,
        String eventType,
        Instant occurredAt,
        String summary,
        String payload
) {
}
