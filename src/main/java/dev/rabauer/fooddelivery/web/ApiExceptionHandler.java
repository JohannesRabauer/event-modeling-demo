package dev.rabauer.fooddelivery.web;

import dev.rabauer.fooddelivery.domain.order.OrderException;
import dev.rabauer.fooddelivery.infrastructure.events.OptimisticConcurrencyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(OrderException.OrderNotFound.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public ApiError handleNotFound(OrderException.OrderNotFound exception) {
        return new ApiError("ORDER_NOT_FOUND", exception.getMessage());
    }

    @ExceptionHandler({OrderException.OrderAlreadyExists.class, OrderException.InvalidTransition.class, OptimisticConcurrencyException.class})
    @ResponseStatus(HttpStatus.CONFLICT)
    public ApiError handleConflict(RuntimeException exception) {
        return new ApiError("ORDER_CONFLICT", exception.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public ApiError handleValidation(MethodArgumentNotValidException exception) {
        return new ApiError("VALIDATION_ERROR", exception.getBindingResult().getAllErrors().getFirst().getDefaultMessage());
    }

    public record ApiError(String code, String message) {
    }
}
