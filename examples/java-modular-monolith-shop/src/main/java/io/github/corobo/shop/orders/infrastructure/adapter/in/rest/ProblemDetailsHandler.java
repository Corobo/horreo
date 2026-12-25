package io.github.corobo.shop.orders.infrastructure.adapter.in.rest;

import io.github.corobo.shop.orders.domain.InvalidValueException;
import io.github.corobo.shop.orders.domain.OrderNotFoundException;
import io.github.corobo.shop.orders.domain.OutOfStockException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns the errors of the orders module into RFC 9457 problem details.
 */
@RestControllerAdvice(basePackages = "io.github.corobo.shop.orders")
@Order(Ordered.HIGHEST_PRECEDENCE)
class ProblemDetailsHandler {

    @ExceptionHandler(OrderNotFoundException.class)
    ProblemDetail notFound(OrderNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Order not found", exception);
    }

    @ExceptionHandler(OutOfStockException.class)
    ProblemDetail outOfStock(OutOfStockException exception) {
        return problem(HttpStatus.CONFLICT, "Out of stock", exception);
    }

    @ExceptionHandler(InvalidValueException.class)
    ProblemDetail invalidValue(InvalidValueException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", exception);
    }

    private static ProblemDetail problem(HttpStatus status, String title, Exception exception) {
        var problem = ProblemDetail.forStatusAndDetail(status, exception.getMessage());
        problem.setTitle(title);
        return problem;
    }
}
