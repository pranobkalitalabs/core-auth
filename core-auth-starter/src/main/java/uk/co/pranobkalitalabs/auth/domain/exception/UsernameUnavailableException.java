package uk.co.pranobkalitalabs.auth.domain.exception;

import org.springframework.http.HttpStatus;

/** 409 – the username is already taken (case-insensitive). */
public class UsernameUnavailableException extends CoreAuthException {

    public UsernameUnavailableException(String username) {
        super(HttpStatus.CONFLICT, "username-unavailable", "Username unavailable",
                "The username '" + username + "' is already taken.");
    }
}
