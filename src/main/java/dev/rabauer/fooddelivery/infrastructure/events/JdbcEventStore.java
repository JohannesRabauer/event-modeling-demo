package dev.rabauer.fooddelivery.infrastructure.events;

import dev.rabauer.fooddelivery.domain.order.Order;
import dev.rabauer.fooddelivery.domain.order.OrderEvent;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Repository
public class JdbcEventStore implements EventStore {

    private final JdbcTemplate jdbcTemplate;
    private final OrderEventJsonMapper eventJsonMapper;

    public JdbcEventStore(JdbcTemplate jdbcTemplate, OrderEventJsonMapper eventJsonMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.eventJsonMapper = eventJsonMapper;
    }

    @Override
    public List<OrderEvent> loadOrderStream(UUID orderId) {
        return jdbcTemplate.query(
                """
                        select event_type, payload
                        from event_store
                        where aggregate_type = ? and aggregate_id = ?
                        order by sequence_number
                        """,
                (resultSet, rowNum) -> eventJsonMapper.deserialize(
                        resultSet.getString("event_type"),
                        resultSet.getString("payload")
                ),
                Order.AGGREGATE_TYPE,
                orderId
        );
    }

    @Override
    public List<PersistedOrderEvent> append(UUID orderId, int expectedVersion, List<OrderEvent> events) {
        Integer currentVersion = jdbcTemplate.queryForObject(
                """
                        select coalesce(max(sequence_number), 0)
                        from event_store
                        where aggregate_type = ? and aggregate_id = ?
                        """,
                Integer.class,
                Order.AGGREGATE_TYPE,
                orderId
        );

        if (currentVersion == null || currentVersion != expectedVersion) {
            throw new OptimisticConcurrencyException();
        }

        List<PersistedOrderEvent> persistedEvents = new ArrayList<>();

        for (int index = 0; index < events.size(); index++) {
            OrderEvent event = events.get(index);
            UUID eventId = UUID.randomUUID();
            int sequenceNumber = expectedVersion + index + 1;
            String payload = eventJsonMapper.serialize(event);

            try {
                jdbcTemplate.update(
                        """
                                insert into event_store (
                                    id,
                                    aggregate_type,
                                    aggregate_id,
                                    sequence_number,
                                    event_type,
                                    event_version,
                                    occurred_at,
                                    payload
                                )
                                values (?, ?, ?, ?, ?, ?, ?, ?)
                                """,
                        eventId,
                        Order.AGGREGATE_TYPE,
                        orderId,
                        sequenceNumber,
                        event.type(),
                        1,
                        Timestamp.from(event.occurredAt()),
                        payload
                );
            } catch (DuplicateKeyException exception) {
                throw new OptimisticConcurrencyException();
            }

            persistedEvents.add(new PersistedOrderEvent(
                    eventId,
                    orderId,
                    sequenceNumber,
                    event.type(),
                    event.occurredAt(),
                    payload,
                    event
            ));
        }

        return persistedEvents;
    }
}
