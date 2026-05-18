package dev.rabauer.fooddelivery.projection;

import dev.rabauer.fooddelivery.domain.order.OrderEvent;
import dev.rabauer.fooddelivery.domain.order.OrderStatus;
import dev.rabauer.fooddelivery.infrastructure.events.PersistedOrderEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.util.List;

@Component
public class OrderProjectionUpdater {

    private final JdbcTemplate jdbcTemplate;

    public OrderProjectionUpdater(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void apply(List<PersistedOrderEvent> persistedEvents) {
        persistedEvents.forEach(this::apply);
    }

    private void apply(PersistedOrderEvent persistedEvent) {
        switch (persistedEvent.event()) {
            case OrderEvent.OrderPlaced event -> {
                jdbcTemplate.update(
                        """
                                insert into orders_projection (
                                    order_id, customer_name, delivery_address, status, courier_id, courier_name,
                                    placed_at, preparation_started_at, picked_up_at, delivered_at,
                                    item_count, items_summary, last_event_type, last_updated_at
                                )
                                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                                """,
                        event.orderId(),
                        event.customerName(),
                        event.deliveryAddress(),
                        OrderStatus.PLACED.name(),
                        null,
                        null,
                        Timestamp.from(event.placedAt()),
                        null,
                        null,
                        null,
                        event.items().size(),
                        String.join(", ", event.items()),
                        persistedEvent.eventType(),
                        Timestamp.from(persistedEvent.occurredAt())
                );
                insertHistory(persistedEvent, "Order placed for " + event.customerName());
            }
            case OrderEvent.PreparationStarted event -> {
                jdbcTemplate.update(
                        """
                                update orders_projection
                                set status = ?, preparation_started_at = ?, last_event_type = ?, last_updated_at = ?
                                where order_id = ?
                                """,
                        OrderStatus.PREPARING.name(),
                        Timestamp.from(event.startedAt()),
                        persistedEvent.eventType(),
                        Timestamp.from(persistedEvent.occurredAt()),
                        event.orderId()
                );
                insertHistory(persistedEvent, "Preparation started");
            }
            case OrderEvent.CourierAssigned event -> {
                jdbcTemplate.update(
                        """
                                update orders_projection
                                set status = ?, courier_id = ?, courier_name = ?, last_event_type = ?, last_updated_at = ?
                                where order_id = ?
                                """,
                        OrderStatus.COURIER_ASSIGNED.name(),
                        event.courierId(),
                        event.courierName(),
                        persistedEvent.eventType(),
                        Timestamp.from(persistedEvent.occurredAt()),
                        event.orderId()
                );
                insertHistory(persistedEvent, "Courier assigned: " + event.courierName());
            }
            case OrderEvent.OrderPickedUp event -> {
                jdbcTemplate.update(
                        """
                                update orders_projection
                                set status = ?, picked_up_at = ?, last_event_type = ?, last_updated_at = ?
                                where order_id = ?
                                """,
                        OrderStatus.PICKED_UP.name(),
                        Timestamp.from(event.pickedUpAt()),
                        persistedEvent.eventType(),
                        Timestamp.from(persistedEvent.occurredAt()),
                        event.orderId()
                );
                insertHistory(persistedEvent, "Order picked up");
            }
            case OrderEvent.OrderDelivered event -> {
                jdbcTemplate.update(
                        """
                                update orders_projection
                                set status = ?, delivered_at = ?, last_event_type = ?, last_updated_at = ?
                                where order_id = ?
                                """,
                        OrderStatus.DELIVERED.name(),
                        Timestamp.from(event.deliveredAt()),
                        persistedEvent.eventType(),
                        Timestamp.from(persistedEvent.occurredAt()),
                        event.orderId()
                );
                insertHistory(persistedEvent, "Order delivered");
            }
        }
    }

    private void insertHistory(PersistedOrderEvent persistedEvent, String summary) {
        jdbcTemplate.update(
                """
                        insert into order_event_history (
                            event_id, order_id, sequence_number, event_type, occurred_at, summary, payload
                        )
                        values (?, ?, ?, ?, ?, ?, ?)
                        """,
                persistedEvent.eventId(),
                persistedEvent.aggregateId(),
                persistedEvent.sequenceNumber(),
                persistedEvent.eventType(),
                Timestamp.from(persistedEvent.occurredAt()),
                summary,
                persistedEvent.payload()
        );
    }
}
