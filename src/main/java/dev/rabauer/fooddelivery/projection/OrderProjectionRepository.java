package dev.rabauer.fooddelivery.projection;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderProjectionRepository {

    List<OrderSummary> findAll();

    Optional<OrderSummary> findById(UUID orderId);

    List<OrderHistoryEntry> findHistory(UUID orderId);
}
