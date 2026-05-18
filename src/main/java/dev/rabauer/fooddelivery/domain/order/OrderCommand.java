package dev.rabauer.fooddelivery.domain.order;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public sealed interface OrderCommand permits OrderCommand.PlaceOrder,
        OrderCommand.StartPreparation,
        OrderCommand.AssignCourier,
        OrderCommand.PickUpOrder,
        OrderCommand.DeliverOrder {

    UUID orderId();

    record PlaceOrder(
            UUID orderId,
            String customerName,
            String deliveryAddress,
            List<String> items,
            Instant placedAt
    ) implements OrderCommand {
    }

    record StartPreparation(UUID orderId, Instant startedAt) implements OrderCommand {
    }

    record AssignCourier(
            UUID orderId,
            String courierId,
            String courierName,
            Instant assignedAt
    ) implements OrderCommand {
    }

    record PickUpOrder(UUID orderId, Instant pickedUpAt) implements OrderCommand {
    }

    record DeliverOrder(UUID orderId, Instant deliveredAt) implements OrderCommand {
    }
}
