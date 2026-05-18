package dev.rabauer.fooddelivery.web;

import dev.rabauer.fooddelivery.application.OrderApplicationService;
import dev.rabauer.fooddelivery.projection.OrderHistoryEntry;
import dev.rabauer.fooddelivery.projection.OrderProjectionRepository;
import dev.rabauer.fooddelivery.projection.OrderSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderApplicationService orderApplicationService;
    private final OrderProjectionRepository orderProjectionRepository;

    public OrderController(
            OrderApplicationService orderApplicationService,
            OrderProjectionRepository orderProjectionRepository
    ) {
        this.orderApplicationService = orderApplicationService;
        this.orderProjectionRepository = orderProjectionRepository;
    }

    @GetMapping
    public List<OrderSummary> listOrders() {
        return orderProjectionRepository.findAll();
    }

    @GetMapping("/{orderId}")
    public OrderSummary getOrder(@PathVariable UUID orderId) {
        return orderProjectionRepository.findById(orderId).orElseThrow();
    }

    @GetMapping("/{orderId}/history")
    public List<OrderHistoryEntry> getHistory(@PathVariable UUID orderId) {
        return orderProjectionRepository.findHistory(orderId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderSummary placeOrder(@Valid @RequestBody CreateOrderRequest request) {
        return orderApplicationService.placeOrder(
                request.customerName(),
                request.deliveryAddress(),
                request.items(),
                Instant.now()
        );
    }

    @PostMapping("/{orderId}/preparation")
    public OrderSummary startPreparation(@PathVariable UUID orderId) {
        return orderApplicationService.startPreparation(orderId, Instant.now());
    }

    @PostMapping("/{orderId}/courier")
    public OrderSummary assignCourier(@PathVariable UUID orderId, @Valid @RequestBody AssignCourierRequest request) {
        return orderApplicationService.assignCourier(orderId, request.courierId(), request.courierName(), Instant.now());
    }

    @PostMapping("/{orderId}/pickup")
    public OrderSummary pickUpOrder(@PathVariable UUID orderId) {
        return orderApplicationService.pickUpOrder(orderId, Instant.now());
    }

    @PostMapping("/{orderId}/delivery")
    public OrderSummary deliverOrder(@PathVariable UUID orderId) {
        return orderApplicationService.deliverOrder(orderId, Instant.now());
    }

    public record CreateOrderRequest(
            @NotBlank String customerName,
            @NotBlank String deliveryAddress,
            @NotEmpty List<@NotBlank String> items
    ) {
    }

    public record AssignCourierRequest(
            @NotBlank String courierId,
            @NotBlank String courierName
    ) {
    }
}
