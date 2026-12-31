package uk.co.pranobkalitalabs.auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import uk.co.pranobkalitalabs.auth.api.dto.response.AuthResponse;
import uk.co.pranobkalitalabs.auth.api.dto.response.UserResponse;
import uk.co.pranobkalitalabs.auth.domain.enums.AuthProvider;
import uk.co.pranobkalitalabs.auth.domain.enums.KycStatus;
import uk.co.pranobkalitalabs.auth.domain.enums.Role;
import uk.co.pranobkalitalabs.auth.domain.exception.EmailAlreadyRegisteredException;
import uk.co.pranobkalitalabs.auth.service.AuthService;

@ExtendWith(MockitoExtension.class)
class OAuth2LoginSuccessHandlerUnitTest {

    @Mock
    private AuthService authService;

    @Test
    void redirectsWithJwtInFragmentForGoogleLoginAndInvalidatesSession() throws Exception {
        OAuth2LoginSuccessHandler handler =
                new OAuth2LoginSuccessHandler(authService, "https://app.example.com/callback", "https://app.example.com/login");
        UserResponse user = new UserResponse(UUID.randomUUID(), "ada@example.com", null, "Ada Lovelace",
                null, null, KycStatus.UNVERIFIED, null, AuthProvider.GOOGLE, Role.USER, Instant.now());
        when(authService.loginWithOAuth2(AuthProvider.GOOGLE, "google-sub-1", "ada@example.com", "Ada Lovelace"))
                .thenReturn(AuthResponse.bearer("jwt.token.value", 3600, Instant.now().plusSeconds(3600), user));

        OAuth2AuthenticationToken token = new OAuth2AuthenticationToken(
                new DefaultOAuth2User(
                        List.of(new SimpleGrantedAuthority("ROLE_USER")),
                        Map.of("sub", "google-sub-1", "email", "ada@example.com", "name", "Ada Lovelace"),
                        "sub"),
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                "google");

        MockHttpServletRequest request = new MockHttpServletRequest();
        var session = request.getSession(true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, token);

        assertThat(response.getRedirectedUrl()).isEqualTo("https://app.example.com/callback#token=jwt.token.value");
        assertThat(request.getSession(false)).isNull();
        assertThat(session).isNotNull();
    }

    @Test
    void synthesizesNoreplyEmailForGithubWhenEmailHidden() throws Exception {
        OAuth2LoginSuccessHandler handler =
                new OAuth2LoginSuccessHandler(authService, "/ok", "/fail");
        UserResponse user = new UserResponse(UUID.randomUUID(), "42+octocat@users.noreply.github.com", null, "octocat",
                null, null, KycStatus.UNVERIFIED, null, AuthProvider.GITHUB, Role.USER, Instant.now());
        when(authService.loginWithOAuth2(AuthProvider.GITHUB, "42", "42+octocat@users.noreply.github.com", "octocat"))
                .thenReturn(AuthResponse.bearer("gh-jwt", 3600, Instant.now().plusSeconds(3600), user));

        OAuth2AuthenticationToken token = new OAuth2AuthenticationToken(
                new DefaultOAuth2User(
                        List.of(new SimpleGrantedAuthority("ROLE_USER")),
                        Map.of("id", 42, "login", "octocat"),
                        "id"),
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                "github");

        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, token);

        verify(authService).loginWithOAuth2(AuthProvider.GITHUB, "42", "42+octocat@users.noreply.github.com", "octocat");
        assertThat(response.getRedirectedUrl()).isEqualTo("/ok#token=gh-jwt");
    }

    @Test
    void redirectsToFailureUriWithProblemCodeOnCoreAuthException() throws Exception {
        OAuth2LoginSuccessHandler handler =
                new OAuth2LoginSuccessHandler(authService, "/ok", "/fail");
        when(authService.loginWithOAuth2(AuthProvider.GOOGLE, "sub-2", "taken@example.com", "Taken"))
                .thenThrow(new EmailAlreadyRegisteredException());

        OAuth2AuthenticationToken token = new OAuth2AuthenticationToken(
                new DefaultOAuth2User(
                        List.of(new SimpleGrantedAuthority("ROLE_USER")),
                        Map.of("sub", "sub-2", "email", "taken@example.com", "name", "Taken"),
                        "sub"),
                List.of(new SimpleGrantedAuthority("ROLE_USER")),
                "google");

        MockHttpServletResponse response = new MockHttpServletResponse();
        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, token);

        assertThat(response.getRedirectedUrl()).isEqualTo("/fail#error=email-already-registered");
    }
}
