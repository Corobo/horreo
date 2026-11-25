package io.github.corobo.shop.inventory.infrastructure.adapter.in.rest;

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
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problem.setTitle("Stock item not found");
        return problem;
    }
}
