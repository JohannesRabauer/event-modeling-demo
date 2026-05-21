package com.example.demo;

import com.example.demo.delivery.DeliveryApplicationService;
import com.example.demo.delivery.DeliveryDashboard;
import com.example.demo.delivery.DeliveryEfficiencyView;
import com.example.demo.delivery.DeliveryException;
import com.example.demo.delivery.MonthlySalesView;
import com.example.demo.delivery.OrderItemView;
import com.example.demo.delivery.OrderView;
import com.example.demo.delivery.RouteStatusView;
import com.example.demo.eventstore.StoredEvent;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Text;
import com.vaadin.flow.component.accordion.Accordion;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Pre;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;
import com.vaadin.flow.component.orderedlayout.FlexComponent;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Route("")
@PageTitle("Event-Sourced Delivery Demo")
public class MainView extends VerticalLayout {

    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private final DeliveryApplicationService service;

    private final TextField warehouseAddressField = new TextField("Warehouse address");
    private final EmailField emailField = new EmailField("Customer email");
    private final Select<String> orderSelector = new Select<>();
    private final TextField itemNameField = new TextField("Item");
    private final IntegerField quantityField = new IntegerField("Quantity");
    private final NumberField unitPriceField = new NumberField("Unit price");
    private final TextField customerNameField = new TextField("Customer name");
    private final TextField streetField = new TextField("Street");
    private final TextField cityField = new TextField("City");
    private final TextField areaCodeField = new TextField("Area code");
    private final TextField driverNameField = new TextField("Driver");
    private final TextField locationField = new TextField("Location heartbeat");

    private final Div summaryBar = new Div();
    private final Grid<OrderView> ordersGrid = new Grid<>(OrderView.class, false);
    private final Pre selectedOrderDetails = new Pre();
    private final Grid<StoredEvent> selectedOrderEventsGrid = new Grid<>(StoredEvent.class, false);
    private final Grid<RouteStatusView> routeStatusGrid = new Grid<>(RouteStatusView.class, false);
    private final Grid<DeliveryEfficiencyView> efficiencyGrid = new Grid<>(DeliveryEfficiencyView.class, false);
    private final Grid<MonthlySalesView> monthlySalesGrid = new Grid<>(MonthlySalesView.class, false);

    public MainView(DeliveryApplicationService service) {
        this.service = service;

        setSizeFull();
        setPadding(true);
        setSpacing(true);

        configureDefaults();
        configureGrids();
        orderSelector.addValueChangeListener(event -> refreshView(event.getValue()));

        HorizontalLayout content = new HorizontalLayout(buildCommandPanel(), buildReadModelPanel());
        content.setSizeFull();
        content.setFlexGrow(0, content.getComponentAt(0));
        content.setFlexGrow(1, content.getComponentAt(1));
        content.setAlignItems(FlexComponent.Alignment.START);

        add(
                new H1("Food delivery event-sourced demo"),
                new Paragraph("Commands emit immutable events into a filesystem log. Every view on the page is rebuilt from those stored events."),
                summaryBar,
                content
        );

        refreshView(null);
    }

    private void configureDefaults() {
        warehouseAddressField.setValue("123 W 3rd Ave");
        warehouseAddressField.setWidthFull();

        emailField.setValue("joe@example.com");
        emailField.setWidthFull();

        orderSelector.setLabel("Active order");
        orderSelector.setWidthFull();
        orderSelector.setEmptySelectionAllowed(true);
        orderSelector.setEmptySelectionCaption("Choose an order");

        itemNameField.setValue("Burger");
        itemNameField.setWidthFull();

        quantityField.setValue(1);
        quantityField.setMin(1);

        unitPriceField.setValue(14.50d);
        unitPriceField.setStep(0.5d);

        customerNameField.setValue("Joe Customer");
        streetField.setValue("100 Main St");
        cityField.setValue("Springfield");
        areaCodeField.setValue("90210");

        driverNameField.setValue("John Driver");
        locationField.setValue("North Avenue");

        summaryBar.getStyle()
                .set("background", "var(--lumo-contrast-5pct)")
                .set("padding", "var(--lumo-space-m)")
                .set("border-radius", "var(--lumo-border-radius-m)");

        selectedOrderDetails.getStyle()
                .set("background", "var(--lumo-contrast-5pct)")
                .set("padding", "var(--lumo-space-m)")
                .set("border-radius", "var(--lumo-border-radius-m)")
                .set("white-space", "pre-wrap");
    }

    private void configureGrids() {
        ordersGrid.addColumn(OrderView::orderId).setHeader("Order");
        ordersGrid.addColumn(order -> fallback(order.customerEmail())).setHeader("Customer");
        ordersGrid.addColumn(order -> order.total().toPlainString()).setHeader("Total");
        ordersGrid.addColumn(order -> fallback(order.routeStatus())).setHeader("Status");
        ordersGrid.addColumn(order -> fallback(order.areaCode())).setHeader("Area code");
        ordersGrid.addColumn(order -> fallback(order.driverName())).setHeader("Driver");
        ordersGrid.setHeight("220px");
        ordersGrid.asSingleSelect().addValueChangeListener(event -> {
            OrderView order = event.getValue();
            if (order != null && !order.orderId().equals(orderSelector.getValue())) {
                orderSelector.setValue(order.orderId());
            }
        });

        selectedOrderEventsGrid.addColumn(StoredEvent::type).setHeader("Event");
        selectedOrderEventsGrid.addColumn(event -> TIMESTAMP_FORMAT.format(event.occurredAt())).setHeader("When");
        selectedOrderEventsGrid.addColumn(event -> formatData(event.data())).setHeader("Data").setAutoWidth(true).setFlexGrow(1);
        selectedOrderEventsGrid.setHeight("280px");

        routeStatusGrid.addColumn(RouteStatusView::orderId).setHeader("Order");
        routeStatusGrid.addColumn(RouteStatusView::driverName).setHeader("Driver");
        routeStatusGrid.addColumn(RouteStatusView::destination).setHeader("Destination");
        routeStatusGrid.addColumn(RouteStatusView::currentLocation).setHeader("Current location");
        routeStatusGrid.addColumn(RouteStatusView::status).setHeader("Status");
        routeStatusGrid.addColumn(route -> formatInstant(route.lastUpdatedAt())).setHeader("Updated");
        routeStatusGrid.setHeight("220px");

        efficiencyGrid.addColumn(DeliveryEfficiencyView::orderId).setHeader("Order");
        efficiencyGrid.addColumn(DeliveryEfficiencyView::driverName).setHeader("Driver");
        efficiencyGrid.addColumn(DeliveryEfficiencyView::areaCode).setHeader("Area code");
        efficiencyGrid.addColumn(DeliveryEfficiencyView::minutesToDeliver).setHeader("Minutes");
        efficiencyGrid.setHeight("220px");

        monthlySalesGrid.addColumn(MonthlySalesView::month).setHeader("Month");
        monthlySalesGrid.addColumn(MonthlySalesView::areaCode).setHeader("Area code");
        monthlySalesGrid.addColumn(sales -> sales.revenue().toPlainString()).setHeader("Revenue");
        monthlySalesGrid.addColumn(MonthlySalesView::orderCount).setHeader("Orders");
        monthlySalesGrid.setHeight("220px");
    }

    private Component buildCommandPanel() {
        VerticalLayout panel = new VerticalLayout();
        panel.setWidth("420px");
        panel.setPadding(false);
        panel.setSpacing(true);

        Accordion accordion = new Accordion();
        accordion.setWidthFull();
        accordion.add("1. Warehouse + customer setup", section(
                warehouseAddressField,
                actionButton("Store WarehouseAdded", () -> {
                    service.addWarehouse(warehouseAddressField.getValue());
                    refreshView(orderSelector.getValue());
                }),
                emailField,
                buttonsRow(
                        actionButton("Store EmailVerified", () -> {
                            service.verifyEmail(emailField.getValue());
                            refreshView(orderSelector.getValue());
                        }),
                        actionButton("Store OrderStarted", () -> {
                            String orderId = service.startOrder(emailField.getValue());
                            refreshView(orderId);
                        })
                )
        ));
        accordion.add("2. Build order", section(
                orderSelector,
                itemNameField,
                buttonsRow(quantityField, unitPriceField),
                buttonsRow(
                        actionButton("Store AddItemToOrder", () -> {
                            service.addItem(
                                    requiredOrder(),
                                    itemNameField.getValue(),
                                    defaultInt(quantityField.getValue(), 1),
                                    BigDecimal.valueOf(defaultDouble(unitPriceField.getValue(), 1d))
                            );
                            refreshView(requiredOrder());
                        }),
                        actionButton("Store FinalizeOrder", () -> {
                            service.finalizeOrder(requiredOrder());
                            refreshView(requiredOrder());
                        })
                )
        ));
        accordion.add("3. Shipping info", section(
                customerNameField,
                streetField,
                buttonsRow(cityField, areaCodeField),
                actionButton("Store AddShippingInfoToOrder", () -> {
                    service.addShippingInfo(
                            requiredOrder(),
                            customerNameField.getValue(),
                            streetField.getValue(),
                            cityField.getValue(),
                            areaCodeField.getValue()
                    );
                    refreshView(requiredOrder());
                })
        ));
        accordion.add("4. Route execution", section(
                driverNameField,
                locationField,
                buttonsRow(
                        actionButton("Store DriverStartedRoute", () -> {
                            service.startRoute(requiredOrder(), driverNameField.getValue());
                            refreshView(requiredOrder());
                        }),
                        actionButton("Store LocationHeartbeat", () -> {
                            service.updateDriverLocation(requiredOrder(), locationField.getValue());
                            refreshView(requiredOrder());
                        }),
                        actionButton("Store DriverArrived", () -> {
                            service.markDriverArrived(requiredOrder());
                            refreshView(requiredOrder());
                        })
                )
        ));
        accordion.open(0);

        panel.add(new H2("Commands"), accordion);
        return panel;
    }

    private Component buildReadModelPanel() {
        VerticalLayout panel = new VerticalLayout();
        panel.setSizeFull();
        panel.setPadding(false);
        panel.setSpacing(true);

        panel.add(
                sectionCard("Current orders", ordersGrid),
                sectionCard("Selected order projection", selectedOrderDetails),
                sectionCard("Selected order event stream", selectedOrderEventsGrid),
                sectionCard("Current route status", routeStatusGrid),
                sectionCard("Delivery efficiency report", efficiencyGrid),
                sectionCard("Monthly sales per area code", monthlySalesGrid)
        );

        Scroller scroller = new Scroller(panel);
        scroller.setSizeFull();
        return scroller;
    }

    private VerticalLayout section(Component... components) {
        VerticalLayout layout = new VerticalLayout(components);
        layout.setPadding(false);
        layout.setSpacing(true);
        return layout;
    }

    private Component sectionCard(String title, Component content) {
        VerticalLayout card = new VerticalLayout();
        card.setWidthFull();
        card.setPadding(true);
        card.setSpacing(true);
        card.getStyle()
                .set("background", "var(--lumo-base-color)")
                .set("border", "1px solid var(--lumo-contrast-10pct)")
                .set("border-radius", "var(--lumo-border-radius-l)");
        card.add(new H3(title), content);
        return card;
    }

    private HorizontalLayout buttonsRow(Component... components) {
        HorizontalLayout layout = new HorizontalLayout(components);
        layout.setWidthFull();
        layout.setAlignItems(FlexComponent.Alignment.END);
        return layout;
    }

    private Button actionButton(String label, Runnable action) {
        Button button = new Button(label, event -> runAction(action));
        button.getStyle().set("white-space", "normal");
        return button;
    }

    private void runAction(Runnable action) {
        try {
            action.run();
        } catch (DeliveryException exception) {
            notifyError(exception.getMessage());
        } catch (RuntimeException exception) {
            notifyError("Unexpected error: " + exception.getMessage());
        }
    }

    private void refreshView(String preferredOrderId) {
        DeliveryDashboard dashboard = service.dashboard();
        List<String> orderIds = dashboard.orders().stream().map(OrderView::orderId).toList();

        orderSelector.setItems(orderIds);

        String currentSelection = Optional.ofNullable(preferredOrderId)
                .filter(orderIds::contains)
                .or(() -> Optional.ofNullable(orderSelector.getValue()).filter(orderIds::contains))
                .or(() -> orderIds.stream().findFirst())
                .orElse(null);

        if (currentSelection == null) {
            orderSelector.clear();
        } else if (!currentSelection.equals(orderSelector.getValue())) {
            orderSelector.setValue(currentSelection);
        }

        summaryBar.removeAll();
        summaryBar.add(new Text("""
Warehouse: %s | Verified emails: %d | Orders: %d | Events on disk: %d
""".formatted(
                fallback(dashboard.warehouseAddress()),
                dashboard.verifiedEmails().size(),
                dashboard.orders().size(),
                dashboard.events().size()
        )));

        ordersGrid.setItems(dashboard.orders());
        routeStatusGrid.setItems(dashboard.routeStatuses());
        efficiencyGrid.setItems(dashboard.deliveryEfficiency());
        monthlySalesGrid.setItems(dashboard.monthlySales());

        OrderView selectedOrder = dashboard.orders().stream()
                .filter(order -> order.orderId().equals(currentSelection))
                .findFirst()
                .orElse(null);

        selectedOrderDetails.setText(formatOrderDetails(selectedOrder, dashboard.verifiedEmails()));
        selectedOrderEventsGrid.setItems(
                dashboard.events().stream()
                        .filter(event -> currentSelection != null && currentSelection.equals(event.aggregateId()))
                        .toList()
        );
    }

    private String requiredOrder() {
        if (orderSelector.getValue() == null || orderSelector.getValue().isBlank()) {
            throw new DeliveryException("Select an order first.");
        }
        return orderSelector.getValue();
    }

    private String formatOrderDetails(OrderView order, List<String> verifiedEmails) {
        if (order == null) {
            return """
No order selected.

Verified emails:
%s
""".formatted(verifiedEmails.isEmpty() ? "- none yet -" : String.join(", ", verifiedEmails));
        }

        String items = order.items().isEmpty()
                ? "- none yet -"
                : order.items().stream()
                .map(this::formatItem)
                .collect(Collectors.joining("\n"));

        return """
Order: %s
Customer email: %s
Customer name: %s
Warehouse: %s
Shipping: %s
Area code: %s
Driver: %s
Current location: %s
Route status: %s
Started: %s
Finalized: %s
Route started: %s
Arrived: %s
Total: %s

Items:
%s
""".formatted(
                order.orderId(),
                fallback(order.customerEmail()),
                fallback(order.customerName()),
                fallback(order.warehouseAddress()),
                fallback(order.shippingAddress()),
                fallback(order.areaCode()),
                fallback(order.driverName()),
                fallback(order.currentLocation()),
                fallback(order.routeStatus()),
                formatInstant(order.startedAt()),
                formatInstant(order.finalizedAt()),
                formatInstant(order.routeStartedAt()),
                formatInstant(order.arrivedAt()),
                order.total().toPlainString(),
                items
        );
    }

    private String formatItem(OrderItemView item) {
        return "- %s x%d @ %s = %s".formatted(
                item.name(),
                item.quantity(),
                item.unitPrice().toPlainString(),
                item.lineTotal().toPlainString()
        );
    }

    private String formatData(Map<String, Object> data) {
        if (data.isEmpty()) {
            return "-";
        }
        return data.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining(", "));
    }

    private String formatInstant(java.time.Instant instant) {
        return instant == null ? "-" : TIMESTAMP_FORMAT.format(instant);
    }

    private int defaultInt(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    private double defaultDouble(Double value, double fallback) {
        return value == null ? fallback : value;
    }

    private String fallback(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    private void notifyError(String message) {
        Notification notification = Notification.show(message, 4000, Notification.Position.MIDDLE);
        notification.addThemeVariants(NotificationVariant.LUMO_ERROR);
    }
}
