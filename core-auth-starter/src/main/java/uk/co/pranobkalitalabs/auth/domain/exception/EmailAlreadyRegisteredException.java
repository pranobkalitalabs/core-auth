package uk.co.pranobkalitalabs.auth.domain.exception;

import org.springframework.http.HttpStatus;

/** 409 – an account with this email already exists. */
public class EmailAlreadyRegisteredException extends CoreAuthException {

    public EmailAlreadyRegisteredException() {
        super(HttpStatus.CONFLICT, "email-already-registered", "Email already registered",
                "An account with this email address already exists.");
    }
}
