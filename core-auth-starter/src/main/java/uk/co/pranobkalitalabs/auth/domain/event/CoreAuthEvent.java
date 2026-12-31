package uk.co.pranobkalitalabs.auth.domain.event;

import java.time.Instant;
import java.util.UUID;
import org.springframework.context.ApplicationEvent;

/**
 * Base type of every event published by core-auth.
 *
 * <p>Listen to all of them with {@code @EventListener void on(CoreAuthEvent event)} or to a specific subtype.
 * Events are published synchronously inside the service transaction; use
 * {@code @TransactionalEventListener} if you only want to react after the commit.
 */
public abstract class CoreAuthEvent extends ApplicationEvent {

    private final UUID userId;
    private final String email;
    private final Instant occurredAt;

    protected CoreAuthEvent(Object source, UUID userId, String email, Instant occurredAt) {
        super(source);
        this.userId = userId;
        this.email = email;
        this.occurredAt = occurredAt;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getEmail() {
        return email;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
