package uk.co.pranobkalitalabs.auth.support;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.test.util.ReflectionTestUtils;
import uk.co.pranobkalitalabs.auth.domain.entity.UserAccount;

/** Test helpers for building {@link UserAccount} instances without a database. */
public final class TestUsers {

    private TestUsers() {
    }

    public static UserAccount persisted(UserAccount user) {
        if (user.getId() == null) {
            ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        }
        return user;
    }

    public static UserAccount local(String email, String username, String passwordHash) {
        return persisted(UserAccount.local(email, username, passwordHash, "Test User", Instant.parse("2026-01-01T00:00:00Z")));
    }

    public static UserAccount withIdentity(UserAccount user, String fullName, LocalDate dateOfBirth, String nationality) {
        user.setFullName(fullName);
        user.setDateOfBirth(dateOfBirth);
        user.setNationality(nationality);
        return user;
    }
}
