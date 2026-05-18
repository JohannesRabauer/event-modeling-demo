package dev.rabauer.fooddelivery.domain.order;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public sealed interface OrderEvent permits OrderEvent.OrderPlaced,
        OrderEvent.PreparationStarted,
        OrderEvent.CourierAssigned,
        OrderEvent.OrderPickedUp,
        OrderEvent.OrderDelivered {

    UUID orderId();

    default String type() {
        return switch (this) {
            case OrderPlaced ignored -> "OrderPlaced";
            case PreparationStarted ignored -> "PreparationStarted";
            case CourierAssigned ignored -> "CourierAssigned";
            case OrderPickedUp ignored -> "OrderPickedUp";
            case OrderDelivered ignored -> "OrderDelivered";
        };
    }

    default Instant occurredAt() {
        return switch (this) {
            case OrderPlaced event -> event.placedAt();
            case PreparationStarted event -> event.startedAt();
            case CourierAssigned event -> event.assignedAt();
            case OrderPickedUp event -> event.pickedUpAt();
            case OrderDelivered event -> event.deliveredAt();
        };
    }

    record OrderPlaced(
            UUID orderId,
            String customerName,
            String deliveryAddress,
            List<String> items,
            Instant placedAt
    ) implements OrderEvent {
    }

    record PreparationStarted(UUID orderId, Instant startedAt) implements OrderEvent {
    }

    record CourierAssigned(
            UUID orderId,
            String courierId,
            String courierName,
            Instant assignedAt
    ) implements OrderEvent {
    }

    record OrderPickedUp(UUID orderId, Instant pickedUpAt) implements OrderEvent {
    }

    record OrderDelivered(UUID orderId, Instant deliveredAt) implements OrderEvent {
    }
}
