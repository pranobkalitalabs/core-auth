package uk.co.pranobkalitalabs.auth.domain.exception;

import java.util.UUID;
import org.springframework.http.HttpStatus;

/** 404 – the authenticated user no longer exists. */
public class UserNotFoundException extends CoreAuthException {

    public UserNotFoundException(UUID userId) {
        super(HttpStatus.NOT_FOUND, "user-not-found", "User not found",
                "No user exists with id " + userId + ".");
    }
}
