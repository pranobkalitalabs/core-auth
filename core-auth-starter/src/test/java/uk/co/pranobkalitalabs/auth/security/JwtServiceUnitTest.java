package uk.co.pranobkalitalabs.auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import uk.co.pranobkalitalabs.auth.domain.entity.UserAccount;
import uk.co.pranobkalitalabs.auth.support.TestUsers;

class JwtServiceUnitTest {

    private static final String SECRET = "unit-test-secret-unit-test-secret-0123456789";
    private static final Instant NOW = Instant.parse("2026-06-01T12:00:00Z");

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final JwtService jwtService = new JwtService(SECRET, "core-auth", Duration.ofMinutes(30), clock);

    @Test
    void issuesHs256TokenWithExpectedClaims() {
        UserAccount user = TestUsers.local("alice@example.com", "Alice_01", "hash");

        JwtService.IssuedToken issued = jwtService.issue(user);
        Jwt jwt = jwtService.decode(issued.value());

        assertThat(jwt.getHeaders()).containsEntry("alg", "HS256");
        assertThat(jwt.getSubject()).isEqualTo(user.getId().toString());
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("core-auth");
        assertThat(jwt.getClaimAsString(JwtService.CLAIM_EMAIL)).isEqualTo("alice@example.com");
        assertThat(jwt.getClaimAsString(JwtService.CLAIM_USERNAME)).isEqualTo("Alice_01");
        assertThat(jwt.getClaimAsStringList(JwtService.CLAIM_ROLES)).containsExactly("USER");
        assertThat(jwt.getClaimAsString(JwtService.CLAIM_KYC)).isEqualTo("UNVERIFIED");
        assertThat(jwt.getId()).isNotBlank();
        assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
        assertThat(jwt.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(30)));
        assertThat(issued.expiresInSeconds()).isEqualTo(1800);
        assertThat(issued.expiresAt()).isEqualTo(NOW.plus(Duration.ofMinutes(30)));
    }

    @Test
    void omitsUsernameClaimWhenUserHasNoUsername() {
        Jwt jwt = jwtService.decode(jwtService.issue(TestUsers.local("bob@example.com", null, "hash")).value());

        assertThat(jwt.hasClaim(JwtService.CLAIM_USERNAME)).isFalse();
    }

    @Test
    void rejectsExpiredToken() {
        Clock twoHoursAgo = Clock.fixed(NOW.minus(Duration.ofHours(2)), ZoneOffset.UTC);
        JwtService issuerInThePast = new JwtService(SECRET, "core-auth", Duration.ofHours(1), twoHoursAgo);
        String token = issuerInThePast.issue(TestUsers.local("carol@example.com", null, "hash")).value();

        assertThatThrownBy(() -> jwtService.decode(token))
                .isInstanceOf(JwtException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() {
        JwtService other = new JwtService("another-secret-another-secret-0123456789!", "core-auth", Duration.ofHours(1), clock);
        String foreignToken = other.issue(TestUsers.local("dave@example.com", null, "hash")).value();

        assertThatThrownBy(() -> jwtService.decode(foreignToken)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTamperedPayload() {
        String token = jwtService.issue(TestUsers.local("erin@example.com", null, "hash")).value();
        String[] parts = token.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]));
        String forged = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.replace("\"USER\"", "\"ADMIN\"").getBytes());

        assertThatThrownBy(() -> jwtService.decode(parts[0] + "." + forged + "." + parts[2]))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTokenFromDifferentIssuer() {
        JwtService otherIssuer = new JwtService(SECRET, "someone-else", Duration.ofHours(1), clock);
        String token = otherIssuer.issue(TestUsers.local("frank@example.com", null, "hash")).value();

        assertThatThrownBy(() -> jwtService.decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void failsFastOnMissingOrShortSecret() {
        assertThatThrownBy(() -> new JwtService(null, "core-auth", Duration.ofHours(1), clock))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("core-auth.jwt.secret is not set");
        assertThatThrownBy(() -> new JwtService("too-short", "core-auth", Duration.ofHours(1), clock))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32 bytes");
    }

    @Test
    void failsFastOnNonPositiveTtl() {
        assertThatThrownBy(() -> new JwtService(SECRET, "core-auth", Duration.ZERO, clock))
                .isInstanceOf(IllegalStateException.class);
    }
}
