package io.github.corobo.shop.checkout.infrastructure.adapter.in.rest;

import io.github.corobo.shop.checkout.domain.CheckoutAlreadyCancelledException;
import io.github.corobo.shop.checkout.domain.CheckoutNotFoundException;
import org.springframework.dao.OptimisticLockingFailureException;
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

    @ExceptionHandler(CheckoutNotFoundException.class)
    ProblemDetail checkoutNotFound(CheckoutNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Checkout not found", exception);
    }

    @ExceptionHandler(CheckoutAlreadyCancelledException.class)
    ProblemDetail checkoutAlreadyCancelled(CheckoutAlreadyCancelledException exception) {
        return problem(HttpStatus.CONFLICT, "Checkout already cancelled", exception);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail concurrentChange(OptimisticLockingFailureException exception) {
        return problem(HttpStatus.CONFLICT, "Changed by another request", exception);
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
