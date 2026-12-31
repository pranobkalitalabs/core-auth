package uk.co.pranobkalitalabs.auth.autoconfigure;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** All settings live under the {@code core-auth} prefix. */
@ConfigurationProperties(prefix = "core-auth")
public class CoreAuthProperties {

    /** Master switch for the whole starter. */
    private boolean enabled = true;

    /**
     * Extra Ant/path patterns that do not require authentication, added to the built-in public paths
     * (register, login, username-available, OAuth2 callbacks, /error). Example: {@code /actuator/health/**}.
     */
    private List<String> publicPaths = new ArrayList<>();

    private final Jwt jwt = new Jwt();
    private final Kyc kyc = new Kyc();
    private final Flyway flyway = new Flyway();
    private final OAuth2 oauth2 = new OAuth2();
    private final Cors cors = new Cors();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public List<String> getPublicPaths() {
        return publicPaths;
    }

    public void setPublicPaths(List<String> publicPaths) {
        this.publicPaths = publicPaths;
    }

    public Jwt getJwt() {
        return jwt;
    }

    public Kyc getKyc() {
        return kyc;
    }

    public Flyway getFlyway() {
        return flyway;
    }

    public OAuth2 getOauth2() {
        return oauth2;
    }

    public Cors getCors() {
        return cors;
    }

    public static class Jwt {

        /** HMAC-SHA256 signing secret, at least 32 bytes. Required. Never commit it – use CORE_AUTH_JWT_SECRET. */
        private String secret;

        /** Value of the {@code iss} claim; tokens with another issuer are rejected. */
        private String issuer = "core-auth";

        /** Token lifetime. */
        private Duration ttl = Duration.ofHours(1);

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public Duration getTtl() {
            return ttl;
        }

        public void setTtl(Duration ttl) {
            this.ttl = ttl;
        }
    }

    public static class Kyc {

        /** Minimum age (in whole years) for automated KYC approval. */
        private int minimumAge = 18;

        public int getMinimumAge() {
            return minimumAge;
        }

        public void setMinimumAge(int minimumAge) {
            this.minimumAge = minimumAge;
        }
    }

    public static class Flyway {

        /** Whether to append core-auth's migration location to Spring Boot's Flyway configuration. */
        private boolean enabled = true;

        /** Location of core-auth's migrations (V100+). */
        private String location = "classpath:db/auth-migration";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getLocation() {
            return location;
        }

        public void setLocation(String location) {
            this.location = location;
        }
    }

    public static class OAuth2 {

        /** Where the browser is sent after a successful Google/GitHub login; {@code #token=<jwt>} is appended. */
        private String successRedirectUri = "/";

        /** Where the browser is sent after a failed social login; {@code #error=<code>} is appended. */
        private String failureRedirectUri = "/";

        public String getSuccessRedirectUri() {
            return successRedirectUri;
        }

        public void setSuccessRedirectUri(String successRedirectUri) {
            this.successRedirectUri = successRedirectUri;
        }

        public String getFailureRedirectUri() {
            return failureRedirectUri;
        }

        public void setFailureRedirectUri(String failureRedirectUri) {
            this.failureRedirectUri = failureRedirectUri;
        }
    }

    public static class Cors {

        /** Allowed browser origins, e.g. {@code http://localhost:3000}. Empty disables CORS handling. */
        private List<String> allowedOrigins = new ArrayList<>();

        /** Allowed HTTP request headers (e.g. add {@code Idempotency-Key}, {@code X-Request-Id}). */
        private List<String> allowedHeaders = new ArrayList<>(List.of("Authorization", "Content-Type"));

        /** Response headers exposed to browser JavaScript (e.g. {@code X-Request-Id}, {@code Idempotency-Replayed}). */
        private List<String> exposedHeaders = new ArrayList<>();

        /** Whether to send {@code Access-Control-Allow-Credentials: true}. */
        private boolean allowCredentials = false;

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }

        public List<String> getAllowedHeaders() {
            return allowedHeaders;
        }

        public void setAllowedHeaders(List<String> allowedHeaders) {
            this.allowedHeaders = allowedHeaders;
        }

        public List<String> getExposedHeaders() {
            return exposedHeaders;
        }

        public void setExposedHeaders(List<String> exposedHeaders) {
            this.exposedHeaders = exposedHeaders;
        }

        public boolean isAllowCredentials() {
            return allowCredentials;
        }

        public void setAllowCredentials(boolean allowCredentials) {
            this.allowCredentials = allowCredentials;
        }
    }
}
