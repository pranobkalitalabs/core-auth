package uk.co.pranobkalitalabs.auth.domain.exception;

import org.springframework.http.HttpStatus;

/** 400 – username does not match {@code UsernamePolicy}. */
public class InvalidUsernameException extends CoreAuthException {

    public InvalidUsernameException(String detail) {
        super(HttpStatus.BAD_REQUEST, "invalid-username", "Invalid username", detail);
    }
}
