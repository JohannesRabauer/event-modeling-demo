package dev.rabauer.fooddelivery.ui;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import dev.rabauer.fooddelivery.application.OrderApplicationService;
import dev.rabauer.fooddelivery.domain.order.OrderException;
import dev.rabauer.fooddelivery.projection.OrderHistoryEntry;
import dev.rabauer.fooddelivery.projection.OrderProjectionRepository;
import dev.rabauer.fooddelivery.projection.OrderSummary;
import dev.rabauer.fooddelivery.infrastructure.events.OptimisticConcurrencyException;

import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;

@Route("")
@PageTitle("Food Delivery")
public class MainView extends VerticalLayout {

    private final OrderApplicationService orderApplicationService;
    private final OrderProjectionRepository orderProjectionRepository;
    private final Grid<OrderSummary> ordersGrid = new Grid<>(OrderSummary.class, false);
    private final Grid<OrderHistoryEntry> historyGrid = new Grid<>(OrderHistoryEntry.class, false);
    private final TextField customerName = new TextField("Customer name");
    private final TextField deliveryAddress = new TextField("Delivery address");
    private final TextArea orderItems = new TextArea("Items (comma separated)");
    private final TextField courierId = new TextField("Courier ID");
    private final TextField courierName = new TextField("Courier name");
    private final Paragraph selectionLabel = new Paragraph("Select an order to progress it through the workflow.");

    public MainView(
            OrderApplicationService orderApplicationService,
            OrderProjectionRepository orderProjectionRepository
    ) {
        this.orderApplicationService = orderApplicationService;
        this.orderProjectionRepository = orderProjectionRepository;

        setSizeFull();
        add(new H2("Event-Sourced Food Delivery"));
        add(buildCreateSection(), buildWorkflowSection(), buildOrdersLayout());
        configureGrids();
        refreshOrders();
    }

    private VerticalLayout buildCreateSection() {
        customerName.setWidthFull();
        deliveryAddress.setWidthFull();
        orderItems.setWidthFull();
        orderItems.setPlaceholder("Pizza Margherita, Cola");

        Button createOrder = new Button("Place order", event -> {
            try {
                List<String> items = Arrays.stream(orderItems.getValue().split(","))
                        .map(String::trim)
                        .filter(value -> !value.isBlank())
                        .toList();
                OrderSummary createdOrder = orderApplicationService.placeOrder(
                        customerName.getValue(),
                        deliveryAddress.getValue(),
                        items,
                        java.time.Instant.now()
                );
                clearCreateForm();
                refreshOrders();
                selectOrder(createdOrder);
                Notification.show("Created order " + createdOrder.orderId(), 3000, Notification.Position.TOP_END);
            } catch (RuntimeException exception) {
                showError(exception);
            }
        });

        VerticalLayout layout = new VerticalLayout(
                new H2("Create order"),
                customerName,
                deliveryAddress,
                orderItems,
                createOrder
        );
        layout.setPadding(false);
        layout.setWidth("420px");
        return layout;
    }

    private VerticalLayout buildWorkflowSection() {
        courierId.setWidthFull();
        courierName.setWidthFull();

        Button startPreparation = new Button("Start preparation", event -> withSelectedOrder(order ->
                orderApplicationService.startPreparation(order.orderId(), java.time.Instant.now())));
        Button assignCourier = new Button("Assign courier", event -> withSelectedOrder(order ->
                orderApplicationService.assignCourier(order.orderId(), courierId.getValue(), courierName.getValue(), java.time.Instant.now())));
        Button pickUpOrder = new Button("Pick up order", event -> withSelectedOrder(order ->
                orderApplicationService.pickUpOrder(order.orderId(), java.time.Instant.now())));
        Button deliverOrder = new Button("Deliver order", event -> withSelectedOrder(order ->
                orderApplicationService.deliverOrder(order.orderId(), java.time.Instant.now())));

        VerticalLayout layout = new VerticalLayout(
                new H2("Progress selected order"),
                selectionLabel,
                courierId,
                courierName,
                new HorizontalLayout(startPreparation, assignCourier, pickUpOrder, deliverOrder)
        );
        layout.setPadding(false);
        return layout;
    }

    private HorizontalLayout buildOrdersLayout() {
        ordersGrid.setSizeFull();
        historyGrid.setSizeFull();

        VerticalLayout ordersLayout = new VerticalLayout(new H2("Orders"), ordersGrid);
        ordersLayout.setSizeFull();
        VerticalLayout historyLayout = new VerticalLayout(new H2("Event history"), historyGrid);
        historyLayout.setSizeFull();

        HorizontalLayout layout = new HorizontalLayout(ordersLayout, historyLayout);
        layout.setSizeFull();
        layout.setFlexGrow(2, ordersLayout);
        layout.setFlexGrow(1, historyLayout);
        return layout;
    }

    private void configureGrids() {
        ordersGrid.addColumn(OrderSummary::orderId).setHeader("Order ID").setAutoWidth(true);
        ordersGrid.addColumn(OrderSummary::customerName).setHeader("Customer").setAutoWidth(true);
        ordersGrid.addColumn(OrderSummary::status).setHeader("Status").setAutoWidth(true);
        ordersGrid.addColumn(OrderSummary::courierName).setHeader("Courier").setAutoWidth(true);
        ordersGrid.addColumn(order -> order.placedAt() == null ? "" : DateTimeFormatter.ISO_INSTANT.format(order.placedAt()))
                .setHeader("Placed at")
                .setAutoWidth(true);
        ordersGrid.addSelectionListener(event -> event.getFirstSelectedItem().ifPresentOrElse(
                this::selectOrder,
                () -> {
                    selectionLabel.setText("Select an order to progress it through the workflow.");
                    historyGrid.setItems(List.of());
                }
        ));

        historyGrid.addColumn(OrderHistoryEntry::sequenceNumber).setHeader("#").setAutoWidth(true);
        historyGrid.addColumn(OrderHistoryEntry::eventType).setHeader("Event").setAutoWidth(true);
        historyGrid.addColumn(OrderHistoryEntry::summary).setHeader("Summary").setAutoWidth(true);
        historyGrid.addColumn(entry -> DateTimeFormatter.ISO_INSTANT.format(entry.occurredAt()))
                .setHeader("Occurred at")
                .setAutoWidth(true);
    }

    private void refreshOrders() {
        ordersGrid.setItems(orderProjectionRepository.findAll());
    }

    private void selectOrder(OrderSummary order) {
        ordersGrid.select(order);
        selectionLabel.setText("Selected order: " + order.orderId() + " (" + order.status() + ")");
        historyGrid.setItems(orderProjectionRepository.findHistory(order.orderId()));
    }

    private void withSelectedOrder(java.util.function.Function<OrderSummary, OrderSummary> action) {
        OrderSummary selectedOrder = ordersGrid.asSingleSelect().getValue();
        if (selectedOrder == null) {
            Notification.show("Select an order first.", 3000, Notification.Position.TOP_END);
            return;
        }
        try {
            OrderSummary updatedOrder = action.apply(selectedOrder);
            refreshOrders();
            selectOrder(updatedOrder);
        } catch (RuntimeException exception) {
            showError(exception);
        }
    }

    private void clearCreateForm() {
        customerName.clear();
        deliveryAddress.clear();
        orderItems.clear();
    }

    private void showError(RuntimeException exception) {
        if (exception instanceof OrderException || exception instanceof OptimisticConcurrencyException) {
            Notification.show(exception.getMessage(), 4000, Notification.Position.TOP_END);
            return;
        }
        throw exception;
    }
}
