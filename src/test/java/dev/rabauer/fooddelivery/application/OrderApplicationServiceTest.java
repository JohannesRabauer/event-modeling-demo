package dev.rabauer.fooddelivery.application;

import dev.rabauer.fooddelivery.domain.order.OrderStatus;
import dev.rabauer.fooddelivery.projection.OrderHistoryEntry;
import dev.rabauer.fooddelivery.projection.OrderProjectionRepository;
import dev.rabauer.fooddelivery.projection.OrderSummary;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class OrderApplicationServiceTest {

    @Autowired
    private OrderApplicationService orderApplicationService;

    @Autowired
    private OrderProjectionRepository orderProjectionRepository;

    @Test
    void shouldPersistEventsAndUpdateProjection() {
        OrderSummary placedOrder = orderApplicationService.placeOrder(
                "Alice",
                "Main Street 1",
                List.of("Pizza Margherita", "Cola"),
                Instant.parse("2026-05-18T10:15:30Z")
        );

        orderApplicationService.startPreparation(placedOrder.orderId(), Instant.parse("2026-05-18T10:16:00Z"));
        orderApplicationService.assignCourier(placedOrder.orderId(), "courier-1", "Casey", Instant.parse("2026-05-18T10:17:00Z"));
        orderApplicationService.pickUpOrder(placedOrder.orderId(), Instant.parse("2026-05-18T10:18:00Z"));
        OrderSummary deliveredOrder = orderApplicationService.deliverOrder(placedOrder.orderId(), Instant.parse("2026-05-18T10:19:00Z"));

        List<OrderHistoryEntry> history = orderProjectionRepository.findHistory(placedOrder.orderId());

        assertEquals(OrderStatus.DELIVERED, deliveredOrder.status());
        assertEquals(5, history.size());
        assertEquals("OrderDelivered", history.getLast().eventType());
    }
}
