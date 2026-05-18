package dev.rabauer.fooddelivery.infrastructure.events;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.rabauer.fooddelivery.domain.order.OrderEvent;
import org.springframework.stereotype.Component;

@Component
public class OrderEventJsonMapper {

    private final ObjectMapper objectMapper;

    public OrderEventJsonMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String serialize(OrderEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize domain event.", exception);
        }
    }

    public OrderEvent deserialize(String eventType, String payload) {
        try {
            return switch (eventType) {
                case "OrderPlaced" -> objectMapper.readValue(payload, OrderEvent.OrderPlaced.class);
                case "PreparationStarted" -> objectMapper.readValue(payload, OrderEvent.PreparationStarted.class);
                case "CourierAssigned" -> objectMapper.readValue(payload, OrderEvent.CourierAssigned.class);
                case "OrderPickedUp" -> objectMapper.readValue(payload, OrderEvent.OrderPickedUp.class);
                case "OrderDelivered" -> objectMapper.readValue(payload, OrderEvent.OrderDelivered.class);
                default -> throw new IllegalArgumentException("Unknown event type: " + eventType);
            };
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to deserialize domain event.", exception);
        }
    }
}
