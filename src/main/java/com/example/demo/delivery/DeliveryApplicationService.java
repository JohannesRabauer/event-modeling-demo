package com.example.demo.delivery;

import com.example.demo.eventstore.FileSystemEventStore;
import com.example.demo.eventstore.StoredEvent;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
public class DeliveryApplicationService {

    private static final String WAREHOUSE = "warehouse";
    private static final String CUSTOMER = "customer";
    private static final String ORDER = "order";

    private final FileSystemEventStore eventStore;
    private final Clock clock;

    public DeliveryApplicationService(FileSystemEventStore eventStore, Clock clock) {
        this.eventStore = eventStore;
        this.clock = clock;
    }

    public void addWarehouse(String warehouseAddress) {
        String normalizedAddress = requireText(warehouseAddress, "Warehouse address is required.");
        append(WAREHOUSE, "main", "WAREHOUSE_ADDED", Map.of("warehouseAddress", normalizedAddress));
    }

    public void verifyEmail(String email) {
        String normalizedEmail = normalizeEmail(email);
        DeliveryProjection projection = project();
        if (projection.verifiedEmails.contains(normalizedEmail)) {
            throw new DeliveryException("Email is already verified.");
        }

        append(CUSTOMER, normalizedEmail, "EMAIL_VERIFIED", Map.of("email", normalizedEmail));
    }

    public String startOrder(String email) {
        String normalizedEmail = normalizeEmail(email);
        DeliveryProjection projection = project();

        if (projection.warehouseAddress == null || projection.warehouseAddress.isBlank()) {
            throw new DeliveryException("Add a warehouse before starting an order.");
        }
        if (!projection.verifiedEmails.contains(normalizedEmail)) {
            throw new DeliveryException("Email must be verified before an order can be started.");
        }

        String orderId = "ORD-" + StoredEvent.create(ORDER, "temporary", "TEMP", Map.of(), clock)
                .eventId()
                .toString()
                .substring(0, 8)
                .toUpperCase(Locale.ROOT);

        append(
                ORDER,
                orderId,
                "ORDER_STARTED",
                Map.of(
                        "email", normalizedEmail,
                        "warehouseAddress", projection.warehouseAddress
                )
        );
        return orderId;
    }

    public void addItem(String orderId, String itemName, int quantity, BigDecimal unitPrice) {
        OrderState order = requireEditableOrder(orderId);
        String normalizedItemName = requireText(itemName, "Item name is required.");
        if (quantity <= 0) {
            throw new DeliveryException("Quantity must be greater than zero.");
        }
        BigDecimal normalizedPrice = requirePositiveMoney(unitPrice, "Unit price must be greater than zero.");

        append(
                ORDER,
                order.orderId,
                "ITEM_ADDED",
                Map.of(
                        "itemName", normalizedItemName,
                        "quantity", quantity,
                        "unitPrice", normalizedPrice.toPlainString()
                )
        );
    }

    public void finalizeOrder(String orderId) {
        OrderState order = requireOrder(orderId);
        if (order.finalizedAt != null) {
            throw new DeliveryException("Order is already finalized.");
        }
        if (order.items.isEmpty()) {
            throw new DeliveryException("Add at least one item before finalizing the order.");
        }

        append(ORDER, order.orderId, "ORDER_FINALIZED", Map.of());
    }

    public void addShippingInfo(String orderId, String customerName, String street, String city, String areaCode) {
        OrderState order = requireOrder(orderId);
        if (order.finalizedAt == null) {
            throw new DeliveryException("Finalize the order before adding shipping information.");
        }
        if (order.shippingAddress != null) {
            throw new DeliveryException("Shipping information is already set.");
        }

        String normalizedCustomerName = requireText(customerName, "Customer name is required.");
        String normalizedStreet = requireText(street, "Street is required.");
        String normalizedCity = requireText(city, "City is required.");
        String normalizedAreaCode = requireText(areaCode, "Area code is required.");

        append(
                ORDER,
                order.orderId,
                "SHIPPING_INFO_ADDED",
                Map.of(
                        "customerName", normalizedCustomerName,
                        "street", normalizedStreet,
                        "city", normalizedCity,
                        "areaCode", normalizedAreaCode
                )
        );
    }

    public void startRoute(String orderId, String driverName) {
        OrderState order = requireOrder(orderId);
        if (order.finalizedAt == null) {
            throw new DeliveryException("Finalize the order before starting a route.");
        }
        if (order.shippingAddress == null) {
            throw new DeliveryException("Add shipping info before starting a route.");
        }
        if (order.routeStartedAt != null) {
            throw new DeliveryException("Route has already started.");
        }

        append(ORDER, order.orderId, "ROUTE_STARTED", Map.of("driverName", requireText(driverName, "Driver name is required.")));
    }

    public void updateDriverLocation(String orderId, String location) {
        OrderState order = requireOrder(orderId);
        if (order.routeStartedAt == null) {
            throw new DeliveryException("Start the route before sending heartbeats.");
        }
        if (order.arrivedAt != null) {
            throw new DeliveryException("Driver has already arrived.");
        }

        append(ORDER, order.orderId, "DRIVER_LOCATION_UPDATED", Map.of("location", requireText(location, "Location is required.")));
    }

    public void markDriverArrived(String orderId) {
        OrderState order = requireOrder(orderId);
        if (order.routeStartedAt == null) {
            throw new DeliveryException("Start the route before marking arrival.");
        }
        if (order.arrivedAt != null) {
            throw new DeliveryException("Driver has already arrived.");
        }

        append(ORDER, order.orderId, "DRIVER_ARRIVED", Map.of());
    }

    public DeliveryDashboard dashboard() {
        DeliveryProjection projection = project();

        List<OrderView> orders = projection.orders.values().stream()
                .sorted(Comparator.comparing(OrderState::startedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(OrderState::toView)
                .toList();

        List<RouteStatusView> routeStatuses = projection.orders.values().stream()
                .filter(order -> order.routeStartedAt != null)
                .sorted(Comparator.comparing(OrderState::routeStartedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(OrderState::toRouteStatusView)
                .toList();

        List<DeliveryEfficiencyView> deliveryEfficiency = projection.orders.values().stream()
                .filter(order -> order.routeStartedAt != null && order.arrivedAt != null)
                .sorted(Comparator.comparing(OrderState::arrivedAt).reversed())
                .map(order -> new DeliveryEfficiencyView(
                        order.orderId,
                        defaultText(order.driverName, "Unassigned"),
                        defaultText(order.areaCode, "-"),
                        Duration.between(order.routeStartedAt, order.arrivedAt).toMinutes()
                ))
                .toList();

        TreeMap<String, MonthlySalesAccumulator> sales = new TreeMap<>();
        for (OrderState order : projection.orders.values()) {
            if (order.finalizedAt == null || order.areaCode == null) {
                continue;
            }
            String month = YearMonth.from(order.finalizedAt.atZone(ZoneOffset.UTC)).format(DateTimeFormatter.ofPattern("yyyy-MM"));
            String key = month + "|" + order.areaCode;
            sales.computeIfAbsent(key, ignored -> new MonthlySalesAccumulator(month, order.areaCode))
                    .add(order.total());
        }

        List<MonthlySalesView> monthlySales = sales.values().stream()
                .sorted(Comparator.comparing(MonthlySalesAccumulator::month).reversed()
                        .thenComparing(MonthlySalesAccumulator::areaCode))
                .map(MonthlySalesAccumulator::toView)
                .toList();

        return new DeliveryDashboard(
                projection.warehouseAddress,
                projection.verifiedEmails.stream().sorted().toList(),
                orders,
                routeStatuses,
                deliveryEfficiency,
                monthlySales,
                projection.events
        );
    }

    private OrderState requireEditableOrder(String orderId) {
        OrderState order = requireOrder(orderId);
        if (order.finalizedAt != null) {
            throw new DeliveryException("Order is already finalized.");
        }
        return order;
    }

    private OrderState requireOrder(String orderId) {
        String normalizedOrderId = requireText(orderId, "Select an order first.");
        OrderState order = project().orders.get(normalizedOrderId);
        if (order == null) {
            throw new DeliveryException("Order " + normalizedOrderId + " does not exist.");
        }
        return order;
    }

    private DeliveryProjection project() {
        List<StoredEvent> events = eventStore.loadAll();
        DeliveryProjection projection = new DeliveryProjection(events);

        for (StoredEvent event : events) {
            switch (event.type()) {
                case "WAREHOUSE_ADDED" -> projection.warehouseAddress = stringValue(event, "warehouseAddress");
                case "EMAIL_VERIFIED" -> projection.verifiedEmails.add(stringValue(event, "email"));
                case "ORDER_STARTED" -> {
                    OrderState order = projection.orders.computeIfAbsent(event.aggregateId(), OrderState::new);
                    order.customerEmail = stringValue(event, "email");
                    order.warehouseAddress = stringValue(event, "warehouseAddress");
                    order.routeStatus = "Draft";
                    order.startedAt = event.occurredAt();
                }
                case "ITEM_ADDED" -> {
                    OrderState order = projection.orders.computeIfAbsent(event.aggregateId(), OrderState::new);
                    order.items.add(new OrderItemState(
                            stringValue(event, "itemName"),
                            intValue(event, "quantity"),
                            decimalValue(event, "unitPrice")
                    ));
                }
                case "ORDER_FINALIZED" -> {
                    OrderState order = projection.orders.computeIfAbsent(event.aggregateId(), OrderState::new);
                    order.finalizedAt = event.occurredAt();
                    if (order.shippingAddress == null) {
                        order.routeStatus = "Awaiting shipping info";
                    }
                }
                case "SHIPPING_INFO_ADDED" -> {
                    OrderState order = projection.orders.computeIfAbsent(event.aggregateId(), OrderState::new);
                    order.customerName = stringValue(event, "customerName");
                    order.shippingAddress = "%s, %s".formatted(stringValue(event, "street"), stringValue(event, "city"));
                    order.areaCode = stringValue(event, "areaCode");
                    if (order.routeStartedAt == null) {
                        order.routeStatus = "Ready for dispatch";
                    }
                }
                case "ROUTE_STARTED" -> {
                    OrderState order = projection.orders.computeIfAbsent(event.aggregateId(), OrderState::new);
                    order.driverName = stringValue(event, "driverName");
                    order.routeStartedAt = event.occurredAt();
                    order.lastRouteUpdateAt = event.occurredAt();
                    order.currentLocation = defaultText(order.warehouseAddress, "Warehouse");
                    order.routeStatus = "Driver started route";
                }
                case "DRIVER_LOCATION_UPDATED" -> {
                    OrderState order = projection.orders.computeIfAbsent(event.aggregateId(), OrderState::new);
                    order.currentLocation = stringValue(event, "location");
                    order.lastRouteUpdateAt = event.occurredAt();
                    order.routeStatus = "Location heartbeat";
                }
                case "DRIVER_ARRIVED" -> {
                    OrderState order = projection.orders.computeIfAbsent(event.aggregateId(), OrderState::new);
                    order.arrivedAt = event.occurredAt();
                    order.lastRouteUpdateAt = event.occurredAt();
                    order.routeStatus = "Driver arrived";
                }
                default -> throw new IllegalStateException("Unknown event type: " + event.type());
            }
        }

        return projection;
    }

    private void append(String aggregateType, String aggregateId, String type, Map<String, Object> data) {
        eventStore.append(StoredEvent.create(aggregateType, aggregateId, type, data, clock));
    }

    private static String stringValue(StoredEvent event, String key) {
        Object value = event.data().get(key);
        return value == null ? null : value.toString();
    }

    private static int intValue(StoredEvent event, String key) {
        Object value = event.data().get(key);
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Integer.parseInt(Objects.toString(value));
    }

    private static BigDecimal decimalValue(StoredEvent event, String key) {
        Object value = event.data().get(key);
        if (value instanceof Number number) {
            return BigDecimal.valueOf(number.doubleValue()).setScale(2, RoundingMode.HALF_UP);
        }
        return new BigDecimal(Objects.toString(value)).setScale(2, RoundingMode.HALF_UP);
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new DeliveryException(message);
        }
        return value.trim();
    }

    private static String normalizeEmail(String email) {
        return requireText(email, "Email is required.").toLowerCase(Locale.ROOT);
    }

    private static BigDecimal requirePositiveMoney(BigDecimal value, String message) {
        if (value == null || value.signum() <= 0) {
            throw new DeliveryException(message);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String defaultText(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static final class DeliveryProjection {
        private final List<StoredEvent> events;
        private final Map<String, OrderState> orders = new LinkedHashMap<>();
        private final Set<String> verifiedEmails = new LinkedHashSet<>();
        private String warehouseAddress;

        private DeliveryProjection(List<StoredEvent> events) {
            this.events = events;
        }
    }

    private static final class OrderState {
        private final String orderId;
        private final List<OrderItemState> items = new ArrayList<>();
        private String customerEmail;
        private String customerName;
        private String warehouseAddress;
        private String shippingAddress;
        private String areaCode;
        private String driverName;
        private String currentLocation;
        private String routeStatus = "Not started";
        private Instant startedAt;
        private Instant finalizedAt;
        private Instant routeStartedAt;
        private Instant arrivedAt;
        private Instant lastRouteUpdateAt;

        private OrderState(String orderId) {
            this.orderId = orderId;
        }

        private Instant startedAt() {
            return startedAt;
        }

        private Instant routeStartedAt() {
            return routeStartedAt;
        }

        private Instant arrivedAt() {
            return arrivedAt;
        }

        private BigDecimal total() {
            return items.stream()
                    .map(OrderItemState::lineTotal)
                    .reduce(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP), BigDecimal::add);
        }

        private OrderView toView() {
            return new OrderView(
                    orderId,
                    customerEmail,
                    customerName,
                    warehouseAddress,
                    items.stream().map(OrderItemState::toView).toList(),
                    total(),
                    finalizedAt != null,
                    shippingAddress,
                    areaCode,
                    driverName,
                    currentLocation,
                    routeStatus,
                    startedAt,
                    finalizedAt,
                    routeStartedAt,
                    arrivedAt,
                    lastRouteUpdateAt
            );
        }

        private RouteStatusView toRouteStatusView() {
            return new RouteStatusView(
                    orderId,
                    defaultText(driverName, "Unassigned"),
                    defaultText(shippingAddress, "Pending shipping info"),
                    defaultText(currentLocation, defaultText(warehouseAddress, "Warehouse")),
                    routeStatus,
                    lastRouteUpdateAt
            );
        }
    }

    private record OrderItemState(String name, int quantity, BigDecimal unitPrice) {

        private BigDecimal lineTotal() {
            return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        }

        private OrderItemView toView() {
            return new OrderItemView(name, quantity, unitPrice, lineTotal());
        }
    }

    private static final class MonthlySalesAccumulator {
        private final String month;
        private final String areaCode;
        private BigDecimal revenue = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        private int orderCount;

        private MonthlySalesAccumulator(String month, String areaCode) {
            this.month = month;
            this.areaCode = areaCode;
        }

        private void add(BigDecimal amount) {
            revenue = revenue.add(amount).setScale(2, RoundingMode.HALF_UP);
            orderCount++;
        }

        private String month() {
            return month;
        }

        private String areaCode() {
            return areaCode;
        }

        private MonthlySalesView toView() {
            return new MonthlySalesView(month, areaCode, revenue, orderCount);
        }
    }
}
