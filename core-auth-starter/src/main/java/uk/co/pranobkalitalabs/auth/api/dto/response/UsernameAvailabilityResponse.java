package uk.co.pranobkalitalabs.auth.api.dto.response;

/** Returned by {@code GET /v1/auth/username-available}. */
public record UsernameAvailabilityResponse(String username, boolean available) {
}
