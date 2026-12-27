package io.github.corobo.shop.orders.infrastructure.adapter.in.rest;

import io.github.corobo.shop.orders.domain.InvalidValueException;
import io.github.corobo.shop.orders.domain.OrderAlreadyCancelledException;
import io.github.corobo.shop.orders.domain.OrderNotFoundException;
import jakarta.validation.ConstraintViolationException;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.apache.tomcat.util.http.fileupload.FileUploadException;
import org.apache.tomcat.util.http.fileupload.InvalidFileNameException;
import org.apache.tomcat.util.http.fileupload.MultipartStream.MalformedStreamException;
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

    @ExceptionHandler(OrderNotFoundException.class)
    ProblemDetail notFound(OrderNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Order not found", exception);
    }

    @ExceptionHandler(OrderAlreadyCancelledException.class)
    ProblemDetail alreadyCancelled(OrderAlreadyCancelledException exception) {
        return problem(HttpStatus.CONFLICT, "Order already cancelled", exception);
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
