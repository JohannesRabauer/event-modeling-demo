package dev.rabauer.fooddelivery.infrastructure.events;

import dev.rabauer.fooddelivery.domain.order.OrderEvent;

import java.util.List;
import java.util.UUID;

public interface EventStore {

    List<OrderEvent> loadOrderStream(UUID orderId);

    List<PersistedOrderEvent> append(UUID orderId, int expectedVersion, List<OrderEvent> events);
}
