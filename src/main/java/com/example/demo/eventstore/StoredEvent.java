package com.example.demo.eventstore;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record StoredEvent(
        UUID eventId,
        String aggregateType,
        String aggregateId,
        String type,
        Instant occurredAt,
        Map<String, Object> data
) {

    public static StoredEvent create(
            String aggregateType,
            String aggregateId,
            String type,
            Map<String, Object> data,
            Clock clock
    ) {
        return new StoredEvent(
                UUID.randomUUID(),
                aggregateType,
                aggregateId,
                type,
                Instant.now(clock),
                Map.copyOf(data)
        );
    }
}
