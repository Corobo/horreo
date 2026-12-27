package io.github.corobo.shop.checkout.infrastructure.adapter.in.rest;

import io.github.corobo.shop.checkout.domain.CheckoutAlreadyCancelledException;
import io.github.corobo.shop.checkout.domain.CheckoutNotFoundException;
import io.github.corobo.shop.checkout.domain.InvalidValueException;
import jakarta.validation.ConstraintViolationException;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.apache.tomcat.util.http.fileupload.FileUploadException;
import org.apache.tomcat.util.http.fileupload.InvalidFileNameException;
import org.apache.tomcat.util.http.fileupload.MultipartStream.MalformedStreamException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Turns the errors the HTTP API expects into RFC 9457 problem details. Any other one is left to Spring.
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
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "Another request changed it at the same moment; read it again before you retry");
        problem.setTitle("Changed at the same moment");
        return problem;
    }

    @ExceptionHandler(InvalidValueException.class)
    ProblemDetail invalidValue(InvalidValueException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", exception);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ProblemDetail invalidParameter(ConstraintViolationException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", exception);
    }

    @ExceptionHandler(InvalidParameterException.class)
    ProblemDetail unreadableParameters(InvalidParameterException exception) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(exception.getErrorCode()),
                "The parameters of the request cannot be read");
        problem.setTitle("Invalid request");
        return problem;
    }

    @ExceptionHandler(MultipartException.class)
    ProblemDetail unreadableMultipart(MultipartException exception) {
        var cause = exception.getMostSpecificCause();
        if (!(cause instanceof FileUploadException || cause instanceof MalformedStreamException
                || cause instanceof InvalidFileNameException)) {
            throw exception;
        }
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "The multipart body of the request cannot be read");
        problem.setTitle("Invalid request");
        return problem;
    }

    private static ProblemDetail problem(HttpStatus status, String title, Exception exception) {
        var problem = ProblemDetail.forStatusAndDetail(status, exception.getMessage());
        problem.setTitle(title);
        return problem;
    }
}
