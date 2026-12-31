package uk.co.pranobkalitalabs.auth.domain.event;

import java.time.Instant;
import java.util.UUID;
import uk.co.pranobkalitalabs.auth.domain.enums.AuthProvider;

/** Published after a new account is created (password registration or first OAuth2 login). */
public class UserRegisteredEvent extends CoreAuthEvent {

    private final String username;
    private final AuthProvider provider;

    public UserRegisteredEvent(Object source, UUID userId, String email, String username, AuthProvider provider, Instant occurredAt) {
        super(source, userId, email, occurredAt);
        this.username = username;
        this.provider = provider;
    }

    /** May be {@code null} – usernames are optional. */
    public String getUsername() {
        return username;
    }

    public AuthProvider getProvider() {
        return provider;
    }

    @Override
    public String toString() {
        return "UserRegisteredEvent[userId=" + getUserId() + ", provider=" + provider + "]";
    }
}
