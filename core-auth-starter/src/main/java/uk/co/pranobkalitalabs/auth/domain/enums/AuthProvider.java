package uk.co.pranobkalitalabs.auth.domain.enums;

import java.util.Locale;
import java.util.Optional;

/** How a user account authenticates. */
public enum AuthProvider {
    LOCAL,
    GOOGLE,
    GITHUB;

    /** Maps a Spring Security OAuth2 client registration id (e.g. {@code google}) to a provider. */
    public static Optional<AuthProvider> fromRegistrationId(String registrationId) {
        if (registrationId == null) {
            return Optional.empty();
        }
        return switch (registrationId.toLowerCase(Locale.ROOT)) {
            case "google" -> Optional.of(GOOGLE);
            case "github" -> Optional.of(GITHUB);
            default -> Optional.empty();
        };
    }
}
