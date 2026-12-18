package io.github.corobo.shop.billing.adapter.in.rest;

import io.github.corobo.shop.billing.entity.InvoiceAlreadyPaidException;
import io.github.corobo.shop.billing.entity.InvoiceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns every error of the HTTP API into an RFC 9457 problem detail.
 */
@RestControllerAdvice
class ProblemDetailsHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(InvoiceNotFoundException.class)
    ProblemDetail invoiceNotFound(InvoiceNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Invoice not found", exception);
    }

    @ExceptionHandler(InvoiceAlreadyPaidException.class)
    ProblemDetail invoiceAlreadyPaid(InvoiceAlreadyPaidException exception) {
        return problem(HttpStatus.CONFLICT, "Invoice already paid", exception);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail invalid(IllegalArgumentException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", exception);
    }

    private static ProblemDetail problem(HttpStatus status, String title, Exception exception) {
        var problem = ProblemDetail.forStatusAndDetail(status, exception.getMessage());
        problem.setTitle(title);
        return problem;
    }
}
