package dev.rabauer.fooddelivery.domain.order;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderTest {

    @Test
    void shouldEmitFullOrderLifecycle() {
        UUID orderId = UUID.randomUUID();
        Order order = Order.rehydrate(orderId, List.of());

        List<OrderEvent> placed = order.handle(new OrderCommand.PlaceOrder(
                orderId,
                "Alice",
                "Main Street 1",
                List.of("Pizza", "Cola"),
                Instant.parse("2026-05-18T10:15:30Z")
        ));

        Order placedOrder = Order.rehydrate(orderId, placed);
        List<OrderEvent> started = placedOrder.handle(new OrderCommand.StartPreparation(orderId, Instant.parse("2026-05-18T10:16:00Z")));
        Order preparingOrder = Order.rehydrate(orderId, List.of(placed.getFirst(), started.getFirst()));
        List<OrderEvent> assigned = preparingOrder.handle(new OrderCommand.AssignCourier(orderId, "courier-1", "Casey", Instant.parse("2026-05-18T10:17:00Z")));
        Order assignedOrder = Order.rehydrate(orderId, List.of(placed.getFirst(), started.getFirst(), assigned.getFirst()));
        List<OrderEvent> pickedUp = assignedOrder.handle(new OrderCommand.PickUpOrder(orderId, Instant.parse("2026-05-18T10:18:00Z")));
        Order pickedUpOrder = Order.rehydrate(orderId, List.of(placed.getFirst(), started.getFirst(), assigned.getFirst(), pickedUp.getFirst()));
        List<OrderEvent> delivered = pickedUpOrder.handle(new OrderCommand.DeliverOrder(orderId, Instant.parse("2026-05-18T10:19:00Z")));

        assertEquals("OrderPlaced", placed.getFirst().type());
        assertEquals("PreparationStarted", started.getFirst().type());
        assertEquals("CourierAssigned", assigned.getFirst().type());
        assertEquals("OrderPickedUp", pickedUp.getFirst().type());
        assertEquals("OrderDelivered", delivered.getFirst().type());
    }

    @Test
    void shouldRejectDeliveryBeforePickup() {
        UUID orderId = UUID.randomUUID();
        Order order = Order.rehydrate(orderId, List.of(
                new OrderEvent.OrderPlaced(orderId, "Alice", "Main Street 1", List.of("Pizza"), Instant.parse("2026-05-18T10:15:30Z"))
        ));

        assertThrows(
                OrderException.InvalidTransition.class,
                () -> order.handle(new OrderCommand.DeliverOrder(orderId, Instant.parse("2026-05-18T10:16:00Z")))
        );
    }
}
