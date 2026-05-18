package dev.rabauer.fooddelivery.infrastructure.events;

public final class OptimisticConcurrencyException extends RuntimeException {

    public OptimisticConcurrencyException() {
        super("The order was modified concurrently. Reload and try again.");
    }
}
