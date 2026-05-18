package dev.rabauer.fooddelivery.projection;

import dev.rabauer.fooddelivery.domain.order.OrderStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JdbcOrderProjectionRepository implements OrderProjectionRepository {

    private final JdbcTemplate jdbcTemplate;

    public JdbcOrderProjectionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<OrderSummary> findAll() {
        return jdbcTemplate.query(
                """
                        select order_id, customer_name, delivery_address, status, courier_id, courier_name,
                               placed_at, preparation_started_at, picked_up_at, delivered_at,
                               item_count, items_summary, last_event_type, last_updated_at
                        from orders_projection
                        order by placed_at desc, order_id desc
                        """,
                (resultSet, rowNum) -> mapSummary(resultSet)
        );
    }

    @Override
    public Optional<OrderSummary> findById(UUID orderId) {
        return jdbcTemplate.query(
                """
                        select order_id, customer_name, delivery_address, status, courier_id, courier_name,
                               placed_at, preparation_started_at, picked_up_at, delivered_at,
                               item_count, items_summary, last_event_type, last_updated_at
                        from orders_projection
                        where order_id = ?
                        """,
                (resultSet, rowNum) -> mapSummary(resultSet),
                orderId
        ).stream().findFirst();
    }

    @Override
    public List<OrderHistoryEntry> findHistory(UUID orderId) {
        return jdbcTemplate.query(
                """
                        select event_id, order_id, sequence_number, event_type, occurred_at, summary, payload
                        from order_event_history
                        where order_id = ?
                        order by sequence_number
                        """,
                (resultSet, rowNum) -> new OrderHistoryEntry(
                        UUID.fromString(resultSet.getString("event_id")),
                        UUID.fromString(resultSet.getString("order_id")),
                        resultSet.getInt("sequence_number"),
                        resultSet.getString("event_type"),
                        resultSet.getTimestamp("occurred_at").toInstant(),
                        resultSet.getString("summary"),
                        resultSet.getString("payload")
                ),
                orderId
        );
    }

    private OrderSummary mapSummary(java.sql.ResultSet resultSet) throws java.sql.SQLException {
        return new OrderSummary(
                UUID.fromString(resultSet.getString("order_id")),
                resultSet.getString("customer_name"),
                resultSet.getString("delivery_address"),
                OrderStatus.valueOf(resultSet.getString("status")),
                resultSet.getString("courier_id"),
                resultSet.getString("courier_name"),
                timestampToInstant(resultSet.getTimestamp("placed_at")),
                timestampToInstant(resultSet.getTimestamp("preparation_started_at")),
                timestampToInstant(resultSet.getTimestamp("picked_up_at")),
                timestampToInstant(resultSet.getTimestamp("delivered_at")),
                resultSet.getInt("item_count"),
                resultSet.getString("items_summary"),
                resultSet.getString("last_event_type"),
                resultSet.getTimestamp("last_updated_at").toInstant()
        );
    }

    private java.time.Instant timestampToInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
