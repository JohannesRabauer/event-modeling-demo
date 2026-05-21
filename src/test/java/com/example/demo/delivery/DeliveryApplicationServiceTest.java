package com.example.demo.delivery;

import com.example.demo.eventstore.FileSystemEventStore;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeliveryApplicationServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void startOrderRequiresWarehouseAndVerifiedEmail() {
        MutableClock clock = new MutableClock(Instant.parse("2026-05-21T12:00:00Z"));
        DeliveryApplicationService service = service(clock);

        assertThrows(DeliveryException.class, () -> service.startOrder("joe@example.com"));

        service.addWarehouse("123 W 3rd Ave");
        assertThrows(DeliveryException.class, () -> service.startOrder("joe@example.com"));

        service.verifyEmail("joe@example.com");
        String orderId = service.startOrder("joe@example.com");

        DeliveryDashboard dashboard = service.dashboard();
        assertTrue(orderId.startsWith("ORD-"));
        assertEquals("123 W 3rd Ave", dashboard.warehouseAddress());
        assertEquals(1, dashboard.orders().size());
        assertEquals("joe@example.com", dashboard.orders().getFirst().customerEmail());
    }

    @Test
    void rebuildsOrderStateFromFilesystemEvents() {
        MutableClock clock = new MutableClock(Instant.parse("2026-05-21T12:00:00Z"));
        DeliveryApplicationService service = service(clock);

        service.addWarehouse("123 W 3rd Ave");
        clock.advance(Duration.ofMinutes(1));
        service.verifyEmail("joe@example.com");
        clock.advance(Duration.ofMinutes(1));
        String orderId = service.startOrder("joe@example.com");
        clock.advance(Duration.ofMinutes(1));
        service.addItem(orderId, "Burger", 2, new BigDecimal("14.50"));
        clock.advance(Duration.ofMinutes(1));
        service.finalizeOrder(orderId);
        clock.advance(Duration.ofMinutes(1));
        service.addShippingInfo(orderId, "Joe Customer", "100 Main St", "Springfield", "90210");
        clock.advance(Duration.ofMinutes(1));
        service.startRoute(orderId, "John Driver");
        clock.advance(Duration.ofMinutes(15));
        service.updateDriverLocation(orderId, "Downtown");
        clock.advance(Duration.ofMinutes(12));
        service.markDriverArrived(orderId);

        DeliveryApplicationService replayedService = service(clock);
        DeliveryDashboard dashboard = replayedService.dashboard();

        OrderView order = dashboard.orders().getFirst();
        assertEquals(orderId, order.orderId());
        assertEquals("Driver arrived", order.routeStatus());
        assertEquals("Downtown", order.currentLocation());
        assertEquals(new BigDecimal("29.00"), order.total());
        assertNotNull(order.arrivedAt());
        assertEquals(9, dashboard.events().size());
        assertFalse(dashboard.deliveryEfficiency().isEmpty());
        assertEquals(27, dashboard.deliveryEfficiency().getFirst().minutesToDeliver());
    }

    @Test
    void aggregatesMonthlySalesPerAreaCode() {
        MutableClock clock = new MutableClock(Instant.parse("2026-05-21T12:00:00Z"));
        DeliveryApplicationService service = service(clock);

        service.addWarehouse("123 W 3rd Ave");
        service.verifyEmail("joe@example.com");

        String firstOrder = service.startOrder("joe@example.com");
        service.addItem(firstOrder, "Burger", 2, new BigDecimal("10.00"));
        service.finalizeOrder(firstOrder);
        service.addShippingInfo(firstOrder, "Joe Customer", "100 Main St", "Springfield", "90210");

        clock.advance(Duration.ofDays(2));

        String secondOrder = service.startOrder("joe@example.com");
        service.addItem(secondOrder, "Pizza", 1, new BigDecimal("18.50"));
        service.finalizeOrder(secondOrder);
        service.addShippingInfo(secondOrder, "Joe Customer", "200 Lake Rd", "Springfield", "90210");

        DeliveryDashboard dashboard = service.dashboard();

        assertEquals(1, dashboard.monthlySales().size());
        MonthlySalesView monthlySales = dashboard.monthlySales().getFirst();
        assertEquals("2026-05", monthlySales.month());
        assertEquals("90210", monthlySales.areaCode());
        assertEquals(new BigDecimal("38.50"), monthlySales.revenue());
        assertEquals(2, monthlySales.orderCount());
    }

    private DeliveryApplicationService service(Clock clock) {
        FileSystemEventStore eventStore = new FileSystemEventStore(
                tempDir.resolve("events.ndjson").toString(),
                new ObjectMapper().findAndRegisterModules()
        );
        return new DeliveryApplicationService(eventStore, clock);
    }

    private static final class MutableClock extends Clock {
        private Instant currentInstant;

        private MutableClock(Instant currentInstant) {
            this.currentInstant = currentInstant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return currentInstant;
        }

        private void advance(Duration duration) {
            currentInstant = currentInstant.plus(duration);
        }
    }
}
