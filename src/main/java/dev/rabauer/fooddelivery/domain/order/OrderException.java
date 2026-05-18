package dev.rabauer.fooddelivery.domain.order;

public class OrderException extends RuntimeException {

    public OrderException(String message) {
        super(message);
    }

    public static final class OrderAlreadyExists extends OrderException {
        public OrderAlreadyExists() {
            super("Order already exists.");
        }
    }

    public static final class OrderNotFound extends OrderException {
        public OrderNotFound() {
            super("Order not found.");
        }
    }

    public static final class InvalidTransition extends OrderException {
        public InvalidTransition(String message) {
            super(message);
        }
    }
}
