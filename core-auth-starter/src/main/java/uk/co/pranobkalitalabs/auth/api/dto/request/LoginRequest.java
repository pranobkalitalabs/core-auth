package uk.co.pranobkalitalabs.auth.api.dto.request;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /v1/auth/login}.
 *
 * <p>{@code identifier} may be an email address or a username. The legacy {@code email} field is still accepted
 * when {@code identifier} is absent.
 */
public record LoginRequest(
        @Size(max = 320) String identifier,
        @Size(max = 320) String email,
        @NotBlank @Size(max = 128) String password) {

    /** The value used to look the user up: {@code identifier}, falling back to {@code email}. */
    public String resolvedIdentifier() {
        if (identifier != null && !identifier.isBlank()) {
            return identifier.trim();
        }
        return email == null ? null : email.trim();
    }

    @AssertTrue(message = "either 'identifier' (email or username) or 'email' must be provided")
    public boolean isIdentifierProvided() {
        String value = resolvedIdentifier();
        return value != null && !value.isEmpty();
    }

    @Override
    public String toString() {
        return "LoginRequest[identifier=" + resolvedIdentifier() + ", password=***]";
    }
}
