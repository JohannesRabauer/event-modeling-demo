package dev.rabauer.fooddelivery.domain.order;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Order {

    public static final String AGGREGATE_TYPE = "Order";

    private final UUID orderId;
    private String customerName;
    private String deliveryAddress;
    private List<String> items = List.of();
    private OrderStatus status;
    private String courierId;
    private String courierName;
    private int version;

    private Order(UUID orderId) {
        this.orderId = orderId;
    }

    public static Order rehydrate(UUID orderId, List<OrderEvent> history) {
        Order order = new Order(orderId);
        history.forEach(order::apply);
        return order;
    }

    public UUID orderId() {
        return orderId;
    }

    public int version() {
        return version;
    }

    public List<OrderEvent> handle(OrderCommand command) {
        return switch (command) {
            case OrderCommand.PlaceOrder placeOrder -> List.of(handle(placeOrder));
            case OrderCommand.StartPreparation startPreparation -> List.of(handle(startPreparation));
            case OrderCommand.AssignCourier assignCourier -> List.of(handle(assignCourier));
            case OrderCommand.PickUpOrder pickUpOrder -> List.of(handle(pickUpOrder));
            case OrderCommand.DeliverOrder deliverOrder -> List.of(handle(deliverOrder));
        };
    }

    private OrderEvent handle(OrderCommand.PlaceOrder command) {
        if (status != null) {
            throw new OrderException.OrderAlreadyExists();
        }
        if (command.items() == null || command.items().isEmpty()) {
            throw new OrderException.InvalidTransition("An order must contain at least one item.");
        }
        return new OrderEvent.OrderPlaced(
                command.orderId(),
                command.customerName().trim(),
                command.deliveryAddress().trim(),
                List.copyOf(command.items()),
                command.placedAt()
        );
    }

    private OrderEvent handle(OrderCommand.StartPreparation command) {
        requireExisting();
        if (status != OrderStatus.PLACED) {
            throw new OrderException.InvalidTransition("Preparation can only start for a placed order.");
        }
        return new OrderEvent.PreparationStarted(command.orderId(), command.startedAt());
    }

    private OrderEvent handle(OrderCommand.AssignCourier command) {
        requireExisting();
        if (status == OrderStatus.DELIVERED) {
            throw new OrderException.InvalidTransition("A delivered order cannot receive a courier.");
        }
        if (courierId != null) {
            throw new OrderException.InvalidTransition("A courier has already been assigned.");
        }
        if (status != OrderStatus.PLACED && status != OrderStatus.PREPARING) {
            throw new OrderException.InvalidTransition("A courier can only be assigned after placement or during preparation.");
        }
        return new OrderEvent.CourierAssigned(
                command.orderId(),
                command.courierId().trim(),
                command.courierName().trim(),
                command.assignedAt()
        );
    }

    private OrderEvent handle(OrderCommand.PickUpOrder command) {
        requireExisting();
        if (status != OrderStatus.COURIER_ASSIGNED) {
            throw new OrderException.InvalidTransition("An order can only be picked up after courier assignment.");
        }
        return new OrderEvent.OrderPickedUp(command.orderId(), command.pickedUpAt());
    }

    private OrderEvent handle(OrderCommand.DeliverOrder command) {
        requireExisting();
        if (status != OrderStatus.PICKED_UP) {
            throw new OrderException.InvalidTransition("An order can only be delivered after pickup.");
        }
        return new OrderEvent.OrderDelivered(command.orderId(), command.deliveredAt());
    }

    private void requireExisting() {
        if (status == null) {
            throw new OrderException.OrderNotFound();
        }
    }

    private void apply(OrderEvent event) {
        switch (event) {
            case OrderEvent.OrderPlaced placed -> {
                customerName = placed.customerName();
                deliveryAddress = placed.deliveryAddress();
                items = new ArrayList<>(placed.items());
                status = OrderStatus.PLACED;
            }
            case OrderEvent.PreparationStarted ignored -> status = OrderStatus.PREPARING;
            case OrderEvent.CourierAssigned assigned -> {
                courierId = assigned.courierId();
                courierName = assigned.courierName();
                status = OrderStatus.COURIER_ASSIGNED;
            }
            case OrderEvent.OrderPickedUp ignored -> status = OrderStatus.PICKED_UP;
            case OrderEvent.OrderDelivered ignored -> status = OrderStatus.DELIVERED;
        }
        version++;
    }
}
