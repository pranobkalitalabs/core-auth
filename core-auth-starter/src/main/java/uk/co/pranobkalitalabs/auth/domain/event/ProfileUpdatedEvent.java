package uk.co.pranobkalitalabs.auth.domain.event;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** Published when {@code PATCH /v1/auth/me} actually changed at least one field. */
public class ProfileUpdatedEvent extends CoreAuthEvent {

    public static final String FULL_NAME = "fullName";
    public static final String USERNAME = "username";
    public static final String DATE_OF_BIRTH = "dateOfBirth";
    public static final String NATIONALITY = "nationality";

    private final Set<String> changedFields;

    public ProfileUpdatedEvent(Object source, UUID userId, String email, Set<String> changedFields, Instant occurredAt) {
        super(source, userId, email, occurredAt);
        this.changedFields = Set.copyOf(changedFields);
    }

    /** Names of the changed fields, e.g. {@code fullName}, {@code username}, {@code dateOfBirth}, {@code nationality}. */
    public Set<String> getChangedFields() {
        return changedFields;
    }

    @Override
    public String toString() {
        return "ProfileUpdatedEvent[userId=" + getUserId() + ", changedFields=" + changedFields + "]";
    }
}
