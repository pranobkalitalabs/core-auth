package uk.co.pranobkalitalabs.auth.api.dto.response;

import java.time.Instant;

/** Returned by register, login and the OAuth2 flow. */
public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        Instant expiresAt,
        UserResponse user) {

    public static AuthResponse bearer(String accessToken, long expiresIn, Instant expiresAt, UserResponse user) {
        return new AuthResponse(accessToken, "Bearer", expiresIn, expiresAt, user);
    }

    @Override
    public String toString() {
        return "AuthResponse[tokenType=" + tokenType + ", expiresAt=" + expiresAt + ", user=" + user.id() + "]";
    }
}
