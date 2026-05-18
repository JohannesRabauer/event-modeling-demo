package dev.rabauer.fooddelivery.application;

import dev.rabauer.fooddelivery.domain.order.Order;
import dev.rabauer.fooddelivery.domain.order.OrderCommand;
import dev.rabauer.fooddelivery.domain.order.OrderEvent;
import dev.rabauer.fooddelivery.infrastructure.events.EventStore;
import dev.rabauer.fooddelivery.projection.OrderProjectionRepository;
import dev.rabauer.fooddelivery.projection.OrderProjectionUpdater;
import dev.rabauer.fooddelivery.projection.OrderSummary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class OrderApplicationService {

    private final EventStore eventStore;
    private final OrderProjectionUpdater projectionUpdater;
    private final OrderProjectionRepository projectionRepository;

    public OrderApplicationService(
            EventStore eventStore,
            OrderProjectionUpdater projectionUpdater,
            OrderProjectionRepository projectionRepository
    ) {
        this.eventStore = eventStore;
        this.projectionUpdater = projectionUpdater;
        this.projectionRepository = projectionRepository;
    }

    @Transactional
    public OrderSummary placeOrder(String customerName, String deliveryAddress, List<String> items, Instant placedAt) {
        UUID orderId = UUID.randomUUID();
        Order order = Order.rehydrate(orderId, eventStore.loadOrderStream(orderId));
        List<OrderEvent> newEvents = order.handle(new OrderCommand.PlaceOrder(orderId, customerName, deliveryAddress, items, placedAt));
        projectionUpdater.apply(eventStore.append(orderId, order.version(), newEvents));
        return projectionRepository.findById(orderId).orElseThrow();
    }

    @Transactional
    public OrderSummary startPreparation(UUID orderId, Instant startedAt) {
        return apply(orderId, new OrderCommand.StartPreparation(orderId, startedAt));
    }

    @Transactional
    public OrderSummary assignCourier(UUID orderId, String courierId, String courierName, Instant assignedAt) {
        return apply(orderId, new OrderCommand.AssignCourier(orderId, courierId, courierName, assignedAt));
    }

    @Transactional
    public OrderSummary pickUpOrder(UUID orderId, Instant pickedUpAt) {
        return apply(orderId, new OrderCommand.PickUpOrder(orderId, pickedUpAt));
    }

    @Transactional
    public OrderSummary deliverOrder(UUID orderId, Instant deliveredAt) {
        return apply(orderId, new OrderCommand.DeliverOrder(orderId, deliveredAt));
    }

    private OrderSummary apply(UUID orderId, OrderCommand command) {
        Order order = Order.rehydrate(orderId, eventStore.loadOrderStream(orderId));
        List<OrderEvent> newEvents = order.handle(command);
        projectionUpdater.apply(eventStore.append(orderId, order.version(), newEvents));
        return projectionRepository.findById(orderId).orElseThrow();
    }
}
