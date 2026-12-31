package uk.co.pranobkalitalabs.auth.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.nimbusds.jose.proc.SecurityContext;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import uk.co.pranobkalitalabs.auth.domain.entity.UserAccount;

/**
 * Issues and verifies HS256-signed JWTs.
 *
 * <p>Claims: {@code sub} (user id), {@code iss}, {@code iat}, {@code exp}, {@code jti}, {@code email},
 * {@code username} (if set), {@code roles}, {@code provider}, {@code kyc}.
 */
public class JwtService {

    public static final int MIN_SECRET_BYTES = 32;
    public static final String CLAIM_EMAIL = "email";
    public static final String CLAIM_USERNAME = "username";
    public static final String CLAIM_ROLES = "roles";
    public static final String CLAIM_PROVIDER = "provider";
    public static final String CLAIM_KYC = "kyc";

    private static final Duration CLOCK_SKEW = Duration.ofSeconds(30);

    private final JwtEncoder encoder;
    private final NimbusJwtDecoder decoder;
    private final String issuer;
    private final Duration ttl;
    private final Clock clock;

    public JwtService(String secret, String issuer, Duration ttl, Clock clock) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "core-auth.jwt.secret is not set. Provide a random secret of at least " + MIN_SECRET_BYTES
                            + " bytes, e.g. export CORE_AUTH_JWT_SECRET=\"$(openssl rand -base64 48)\".");
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "core-auth.jwt.secret must be at least " + MIN_SECRET_BYTES + " bytes for HS256 (got " + keyBytes.length + ").");
        }
        if (issuer == null || issuer.isBlank()) {
            throw new IllegalStateException("core-auth.jwt.issuer must not be blank.");
        }
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            throw new IllegalStateException("core-auth.jwt.ttl must be positive.");
        }
        this.issuer = issuer;
        this.ttl = ttl;
        this.clock = Objects.requireNonNull(clock, "clock");

        SecretKey key = new SecretKeySpec(keyBytes, "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<SecurityContext>(key));
        this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();

        JwtTimestampValidator timestampValidator = new JwtTimestampValidator(CLOCK_SKEW);
        timestampValidator.setClock(clock);
        this.decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(timestampValidator, new JwtIssuerValidator(issuer)));
    }

    public IssuedToken issue(UserAccount user) {
        Objects.requireNonNull(user.getId(), "user must be persisted before a token can be issued");
        Instant now = clock.instant();
        Instant expiresAt = now.plus(ttl);

        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(user.getId().toString())
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim(CLAIM_EMAIL, user.getEmail())
                .claim(CLAIM_ROLES, List.of(user.getRole().name()))
                .claim(CLAIM_PROVIDER, user.getProvider().name())
                .claim(CLAIM_KYC, user.getKycStatus().name());
        if (user.getUsername() != null) {
            claims.claim(CLAIM_USERNAME, user.getUsername());
        }

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
        return new IssuedToken(token, expiresAt, ttl.toSeconds());
    }

    /**
     * Verifies signature, issuer and expiry.
     *
     * @throws JwtException if the token is invalid
     */
    public Jwt decode(String token) {
        return decoder.decode(token);
    }

    /** The decoder used by the Spring Security resource server. */
    public JwtDecoder jwtDecoder() {
        return decoder;
    }

    public String getIssuer() {
        return issuer;
    }

    public Duration getTtl() {
        return ttl;
    }

    /** A freshly signed token. */
    public record IssuedToken(String value, Instant expiresAt, long expiresInSeconds) {

        @Override
        public String toString() {
            return "IssuedToken[expiresAt=" + expiresAt + "]";
        }
    }
}
