package uk.co.pranobkalitalabs.auth.domain.exception;

import org.springframework.http.HttpStatus;

/** 401 – unknown identifier or wrong password (deliberately indistinguishable). */
public class InvalidCredentialsException extends CoreAuthException {

    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "invalid-credentials", "Invalid credentials",
                "The identifier or password is incorrect.");
    }
}
