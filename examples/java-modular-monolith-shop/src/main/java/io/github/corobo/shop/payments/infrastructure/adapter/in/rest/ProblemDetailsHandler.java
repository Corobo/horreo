package io.github.corobo.shop.payments.infrastructure.adapter.in.rest;

import io.github.corobo.shop.payments.domain.PaymentNotFoundException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Turns the errors of the payments module into RFC 9457 problem details.
 */
@RestControllerAdvice(basePackages = "io.github.corobo.shop.payments")
@Order(Ordered.HIGHEST_PRECEDENCE)
class ProblemDetailsHandler {

    @ExceptionHandler(PaymentNotFoundException.class)
    ProblemDetail notFound(PaymentNotFoundException exception) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
        problem.setTitle("Payment not found");
        return problem;
    }
}
