package uk.co.pranobkalitalabs.auth.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import uk.co.pranobkalitalabs.auth.api.dto.response.AuthResponse;
import uk.co.pranobkalitalabs.auth.domain.enums.AuthProvider;
import uk.co.pranobkalitalabs.auth.domain.exception.CoreAuthException;
import uk.co.pranobkalitalabs.auth.service.AuthService;

/**
 * Completes Google / GitHub login: provisions (or finds) the account, issues a core-auth JWT and redirects
 * the browser to {@code <successRedirectUri>#token=<jwt>}.
 *
 * <p>The token travels in the URL fragment so it is never sent to a server or written to access logs.
 * On failure the browser is redirected to {@code <failureRedirectUri>#error=<code>}.
 */
public class OAuth2LoginSuccessHandler implements AuthenticationSuccessHandler {

    private static final Logger log = LoggerFactory.getLogger(OAuth2LoginSuccessHandler.class);

    private final AuthService authService;
    private final String successRedirectUri;
    private final String failureRedirectUri;

    public OAuth2LoginSuccessHandler(AuthService authService, String successRedirectUri, String failureRedirectUri) {
        this.authService = authService;
        this.successRedirectUri = successRedirectUri;
        this.failureRedirectUri = failureRedirectUri;
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        String target;
        try {
            if (!(authentication instanceof OAuth2AuthenticationToken oauth)) {
                throw new IllegalStateException("Unexpected authentication type " + authentication.getClass().getName());
            }
            AuthProvider provider = AuthProvider.fromRegistrationId(oauth.getAuthorizedClientRegistrationId())
                    .orElseThrow(() -> new IllegalStateException(
                            "Unsupported OAuth2 provider '" + oauth.getAuthorizedClientRegistrationId() + "'"));
            ExternalIdentity identity = ExternalIdentity.from(provider, oauth.getPrincipal());
            AuthResponse auth = authService.loginWithOAuth2(provider, identity.id(), identity.email(), identity.name());
            target = successRedirectUri + "#token=" + encode(auth.accessToken());
        } catch (CoreAuthException ex) {
            target = failureRedirectUri + "#error=" + encode(ex.getCode());
        } catch (RuntimeException ex) {
            log.warn("OAuth2 login failed: {}", ex.getMessage());
            target = failureRedirectUri + "#error=oauth2-login-failed";
        } finally {
            // The session only existed to carry the OAuth2 authorization request; the API itself is stateless.
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
        }
        response.sendRedirect(target);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    /** Normalised view of the identity returned by Google (OIDC) or GitHub. */
    record ExternalIdentity(String id, String email, String name) {

        static ExternalIdentity from(AuthProvider provider, OAuth2User principal) {
            Map<String, Object> attributes = principal.getAttributes();
            return switch (provider) {
                case GOOGLE -> new ExternalIdentity(
                        string(attributes.get("sub")),
                        string(attributes.get("email")),
                        string(attributes.get("name")));
                case GITHUB -> {
                    String id = string(attributes.get("id"));
                    String login = string(attributes.get("login"));
                    String email = string(attributes.get("email"));
                    if (email == null && id != null && login != null) {
                        email = id + "+" + login + "@users.noreply.github.com";
                    }
                    String name = string(attributes.get("name"));
                    yield new ExternalIdentity(id, email, name != null ? name : login);
                }
                case LOCAL -> throw new IllegalStateException("LOCAL is not an OAuth2 provider");
            };
        }

        private static String string(Object value) {
            return value == null ? null : value.toString();
        }
    }
}
