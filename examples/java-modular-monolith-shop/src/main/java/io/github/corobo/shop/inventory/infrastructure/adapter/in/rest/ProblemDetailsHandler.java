package io.github.corobo.shop.inventory.infrastructure.adapter.in.rest;

import io.github.corobo.shop.inventory.domain.InvalidValueException;
import io.github.corobo.shop.inventory.domain.StockItemNotFoundException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns the errors of the inventory module into RFC 9457 problem details.
 */
@RestControllerAdvice(basePackages = "io.github.corobo.shop.inventory")
@Order(Ordered.HIGHEST_PRECEDENCE)
class ProblemDetailsHandler {

    @ExceptionHandler(StockItemNotFoundException.class)
    ProblemDetail notFound(StockItemNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Stock item not found", exception);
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
