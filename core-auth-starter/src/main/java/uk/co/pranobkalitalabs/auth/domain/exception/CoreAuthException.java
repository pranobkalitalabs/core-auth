package uk.co.pranobkalitalabs.auth.domain.exception;

import org.springframework.http.HttpStatus;

/**
 * Base class of all business exceptions. Rendered as an RFC 7807 {@code ProblemDetail} by
 * {@code CoreAuthExceptionHandler} with type {@code urn:core-auth:problem:<code>}.
 */
public abstract class CoreAuthException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final String title;

    protected CoreAuthException(HttpStatus status, String code, String title, String detail) {
        super(detail);
        this.status = status;
        this.code = code;
        this.title = title;
    }

    public HttpStatus getStatus() {
        return status;
    }

    /** Stable, machine-readable error code (kebab-case). */
    public String getCode() {
        return code;
    }

    public String getTitle() {
        return title;
    }
}
