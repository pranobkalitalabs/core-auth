package uk.co.pranobkalitalabs.auth.api.advice;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import uk.co.pranobkalitalabs.auth.api.controller.AuthController;
import uk.co.pranobkalitalabs.auth.domain.exception.CoreAuthException;
import uk.co.pranobkalitalabs.auth.security.ProblemDetailResponses;

/**
 * Maps exceptions thrown by {@link AuthController} to RFC 7807 {@link ProblemDetail} responses.
 *
 * <p>Scoped to core-auth's own controller so it never changes error handling of the host application.
 */
@RestControllerAdvice(assignableTypes = AuthController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CoreAuthExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(CoreAuthExceptionHandler.class);

    @ExceptionHandler(CoreAuthException.class)
    public ResponseEntity<ProblemDetail> handleCoreAuth(CoreAuthException ex, HttpServletRequest request) {
        return problem(ex.getStatus(), ex.getCode(), ex.getTitle(), ex.getMessage(), request);
    }

    /** Safety net for unique-index races (two registrations with the same email at the same time). */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.debug("Data integrity violation", ex);
        return problem(HttpStatus.CONFLICT, "conflict", "Conflict",
                "The request conflicts with existing data (email or username already in use).", request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex, HttpHeaders headers,
                                                                  HttpStatusCode status, WebRequest request) {
        ProblemDetail body = ex.getBody();
        body.setType(URI.create(ProblemDetailResponses.TYPE_PREFIX + "validation-failed"));
        body.setTitle("Validation failed");
        body.setDetail("One or more fields are invalid.");
        List<Map<String, String>> errors = ex.getBindingResult().getAllErrors().stream()
                .map(error -> Map.of(
                        "field", error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName(),
                        "message", String.valueOf(error.getDefaultMessage())))
                .toList();
        body.setProperty("errors", errors);
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    private static ResponseEntity<ProblemDetail> problem(HttpStatus status, String code, String title, String detail,
                                                         HttpServletRequest request) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setType(URI.create(ProblemDetailResponses.TYPE_PREFIX + code));
        body.setTitle(title);
        body.setInstance(URI.create(request.getRequestURI()));
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
    }
}
