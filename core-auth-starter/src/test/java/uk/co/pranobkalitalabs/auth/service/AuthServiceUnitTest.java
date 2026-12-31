package uk.co.pranobkalitalabs.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import uk.co.pranobkalitalabs.auth.api.dto.request.LoginRequest;
import uk.co.pranobkalitalabs.auth.api.dto.request.RegisterRequest;
import uk.co.pranobkalitalabs.auth.api.dto.request.UpdateProfileRequest;
import uk.co.pranobkalitalabs.auth.api.dto.response.AuthResponse;
import uk.co.pranobkalitalabs.auth.api.dto.response.UserResponse;
import uk.co.pranobkalitalabs.auth.domain.entity.UserAccount;
import uk.co.pranobkalitalabs.auth.domain.enums.AuthProvider;
import uk.co.pranobkalitalabs.auth.domain.enums.KycStatus;
import uk.co.pranobkalitalabs.auth.domain.event.ProfileUpdatedEvent;
import uk.co.pranobkalitalabs.auth.domain.event.UserRegisteredEvent;
import uk.co.pranobkalitalabs.auth.domain.exception.EmailAlreadyRegisteredException;
import uk.co.pranobkalitalabs.auth.domain.exception.InvalidCredentialsException;
import uk.co.pranobkalitalabs.auth.domain.exception.InvalidUsernameException;
import uk.co.pranobkalitalabs.auth.domain.exception.KycStateConflictException;
import uk.co.pranobkalitalabs.auth.domain.exception.UserNotFoundException;
import uk.co.pranobkalitalabs.auth.domain.exception.UsernameUnavailableException;
import uk.co.pranobkalitalabs.auth.repository.UserAccountRepository;
import uk.co.pranobkalitalabs.auth.security.JwtService;
import uk.co.pranobkalitalabs.auth.support.TestUsers;

@ExtendWith(MockitoExtension.class)
class AuthServiceUnitTest {

    private static final Instant NOW = Instant.parse("2026-06-01T12:00:00Z");

    @Mock
    private UserAccountRepository users;

    @Mock
    private ApplicationEventPublisher events;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final JwtService jwtService =
            new JwtService("unit-test-secret-unit-test-secret-0123456789", "core-auth", Duration.ofHours(1), clock);

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(users, passwordEncoder, jwtService, events, clock);
    }

    private void saveAssignsId() {
        when(users.save(any(UserAccount.class))).thenAnswer(invocation -> TestUsers.persisted(invocation.getArgument(0)));
    }

    // ---------------------------------------------------------------- username availability

    @Test
    void usernameAvailabilityIsCaseInsensitiveAndRejectsInvalidFormat() {
        when(users.existsByUsernameIgnoreCase("Taken_Name")).thenReturn(true);
        when(users.existsByUsernameIgnoreCase("free.name")).thenReturn(false);

        assertThat(authService.isUsernameAvailable("Taken_Name")).isFalse();
        assertThat(authService.isUsernameAvailable("free.name")).isTrue();
        assertThat(authService.isUsernameAvailable("no")).isFalse();
        assertThat(authService.isUsernameAvailable("has space")).isFalse();
        assertThat(authService.isUsernameAvailable("a@b.com")).isFalse();
        assertThat(authService.isUsernameAvailable(null)).isFalse();
    }

    // ---------------------------------------------------------------- register

    @Test
    void registerHashesPasswordNormalisesEmailPublishesEventAndReturnsToken() {
        saveAssignsId();

        AuthResponse response = authService.register(
                new RegisterRequest("  Alice@Example.COM ", "s3cret-pass", "Alice_01", " Alice Smith "));

        ArgumentCaptor<UserAccount> saved = ArgumentCaptor.forClass(UserAccount.class);
        verify(users).save(saved.capture());
        UserAccount user = saved.getValue();
        assertThat(user.getEmail()).isEqualTo("alice@example.com");
        assertThat(user.getUsername()).isEqualTo("Alice_01");
        assertThat(user.getFullName()).isEqualTo("Alice Smith");
        assertThat(user.getPasswordHash()).startsWith("$2").isNotEqualTo("s3cret-pass");
        assertThat(passwordEncoder.matches("s3cret-pass", user.getPasswordHash())).isTrue();
        assertThat(user.getKycStatus()).isEqualTo(KycStatus.UNVERIFIED);
        assertThat(user.getCreatedAt()).isEqualTo(NOW);

        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresIn()).isEqualTo(3600);
        assertThat(jwtService.decode(response.accessToken()).getSubject()).isEqualTo(user.getId().toString());
        assertThat(response.user().email()).isEqualTo("alice@example.com");

        ArgumentCaptor<UserRegisteredEvent> event = ArgumentCaptor.forClass(UserRegisteredEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().getUserId()).isEqualTo(user.getId());
        assertThat(event.getValue().getUsername()).isEqualTo("Alice_01");
        assertThat(event.getValue().getProvider()).isEqualTo(AuthProvider.LOCAL);
    }

    @Test
    void registerWithoutUsernameIsAllowed() {
        saveAssignsId();

        AuthResponse response = authService.register(new RegisterRequest("nouser@example.com", "s3cret-pass", null, null));

        assertThat(response.user().username()).isNull();
        verify(users, never()).existsByUsernameIgnoreCase(any());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(users.existsByEmail("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("ALICE@example.com", "s3cret-pass", null, null)))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
        verify(users, never()).save(any());
        verify(events, never()).publishEvent(any());
    }

    @Test
    void registerRejectsDuplicateUsername() {
        when(users.existsByUsernameIgnoreCase("alice")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("new@example.com", "s3cret-pass", "alice", null)))
                .isInstanceOf(UsernameUnavailableException.class);
        verify(users, never()).save(any());
    }

    @Test
    void registerRejectsInvalidUsername() {
        assertThatThrownBy(() -> authService.register(new RegisterRequest("new@example.com", "s3cret-pass", "x", null)))
                .isInstanceOf(InvalidUsernameException.class);
    }

    // ---------------------------------------------------------------- login

    @Test
    void loginByUsername() {
        UserAccount alice = TestUsers.local("alice@example.com", "Alice_01", passwordEncoder.encode("s3cret-pass"));
        when(users.findByUsernameIgnoreCase("alice_01")).thenReturn(Optional.of(alice));

        AuthResponse response = authService.login(new LoginRequest("alice_01", null, "s3cret-pass"));

        assertThat(jwtService.decode(response.accessToken()).getSubject()).isEqualTo(alice.getId().toString());
    }

    @Test
    void loginByEmailIdentifierAndLegacyEmailField() {
        UserAccount alice = TestUsers.local("alice@example.com", null, passwordEncoder.encode("s3cret-pass"));
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));

        assertThat(authService.login(new LoginRequest("Alice@Example.com", null, "s3cret-pass")).user().id())
                .isEqualTo(alice.getId());
        assertThat(authService.login(new LoginRequest(null, "alice@example.com", "s3cret-pass")).user().id())
                .isEqualTo(alice.getId());
    }

    @Test
    void loginWithWrongPasswordFails() {
        UserAccount alice = TestUsers.local("alice@example.com", null, passwordEncoder.encode("s3cret-pass"));
        when(users.findByEmail("alice@example.com")).thenReturn(Optional.of(alice));

        assertThatThrownBy(() -> authService.login(new LoginRequest("alice@example.com", null, "wrong-pass")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginWithUnknownUserFailsWithSameError() {
        when(users.findByUsernameIgnoreCase("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("ghost", null, "whatever-pass")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void loginForOAuthOnlyAccountFails() {
        UserAccount federated = TestUsers.persisted(
                UserAccount.federated(AuthProvider.GITHUB, "42", "octo@example.com", "Octo", NOW));
        when(users.findByEmail("octo@example.com")).thenReturn(Optional.of(federated));

        assertThatThrownBy(() -> authService.login(new LoginRequest("octo@example.com", null, "anything-123")))
                .isInstanceOf(InvalidCredentialsException.class);
    }

    // ---------------------------------------------------------------- profile

    @Test
    void updateProfileChangesOnlyProvidedFieldsAndPublishesEvent() {
        UserAccount alice = TestUsers.local("alice@example.com", "alice", "hash");
        when(users.findById(alice.getId())).thenReturn(Optional.of(alice));
        when(users.existsByUsernameIgnoreCase("alice_new")).thenReturn(false);
        saveAssignsId();

        UserResponse response = authService.updateProfile(alice.getId(),
                new UpdateProfileRequest("Alice Smith", "alice_new", LocalDate.of(1990, 5, 17), "gb"));

        assertThat(response.fullName()).isEqualTo("Alice Smith");
        assertThat(response.username()).isEqualTo("alice_new");
        assertThat(response.dateOfBirth()).isEqualTo(LocalDate.of(1990, 5, 17));
        assertThat(response.nationality()).isEqualTo("GB");

        ArgumentCaptor<ProfileUpdatedEvent> event = ArgumentCaptor.forClass(ProfileUpdatedEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().getChangedFields())
                .containsExactlyInAnyOrder("fullName", "username", "dateOfBirth", "nationality");
    }

    @Test
    void updateProfileWithNoChangesDoesNotPublish() {
        UserAccount alice = TestUsers.local("alice@example.com", "alice", "hash");
        when(users.findById(alice.getId())).thenReturn(Optional.of(alice));

        authService.updateProfile(alice.getId(), new UpdateProfileRequest("Test User", null, null, null));

        verify(users, never()).save(any());
        verify(events, never()).publishEvent(any());
    }

    @Test
    void updateProfileAllowsChangingCaseOfOwnUsername() {
        UserAccount alice = TestUsers.local("alice@example.com", "alice", "hash");
        when(users.findById(alice.getId())).thenReturn(Optional.of(alice));
        saveAssignsId();

        UserResponse response = authService.updateProfile(alice.getId(), new UpdateProfileRequest(null, "Alice", null, null));

        assertThat(response.username()).isEqualTo("Alice");
        verify(users, never()).existsByUsernameIgnoreCase(any());
    }

    @Test
    void updateProfileRejectsTakenUsername() {
        UserAccount alice = TestUsers.local("alice@example.com", "alice", "hash");
        when(users.findById(alice.getId())).thenReturn(Optional.of(alice));
        when(users.existsByUsernameIgnoreCase("bob")).thenReturn(true);

        assertThatThrownBy(() -> authService.updateProfile(alice.getId(), new UpdateProfileRequest(null, "bob", null, null)))
                .isInstanceOf(UsernameUnavailableException.class);
    }

    @Test
    void identityFieldsAreLockedAfterKycVerification() {
        UserAccount alice = TestUsers.withIdentity(TestUsers.local("alice@example.com", "alice", "hash"),
                "Alice Smith", LocalDate.of(1990, 5, 17), "GB");
        alice.applyKycDecision(KycStatus.VERIFIED, NOW);
        when(users.findById(alice.getId())).thenReturn(Optional.of(alice));

        assertThatThrownBy(() -> authService.updateProfile(alice.getId(),
                new UpdateProfileRequest(null, null, LocalDate.of(2000, 1, 1), null)))
                .isInstanceOf(KycStateConflictException.class);
    }

    @Test
    void getProfileOfUnknownUserFails() {
        UUID id = UUID.randomUUID();
        when(users.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.getProfile(id)).isInstanceOf(UserNotFoundException.class);
    }

    // ---------------------------------------------------------------- OAuth2

    @Test
    void oauth2LoginProvisionsNewAccountOnce() {
        when(users.findByProviderAndProviderId(AuthProvider.GOOGLE, "google-123")).thenReturn(Optional.empty());
        when(users.existsByEmail("gina@example.com")).thenReturn(false);
        saveAssignsId();

        AuthResponse response = authService.loginWithOAuth2(AuthProvider.GOOGLE, "google-123", "Gina@Example.com", "Gina");

        assertThat(response.user().provider()).isEqualTo(AuthProvider.GOOGLE);
        assertThat(response.user().email()).isEqualTo("gina@example.com");
        verify(events).publishEvent(any(UserRegisteredEvent.class));
    }

    @Test
    void oauth2LoginReusesExistingIdentity() {
        UserAccount existing = TestUsers.persisted(UserAccount.federated(AuthProvider.GITHUB, "42", "octo@example.com", "Octo", NOW));
        when(users.findByProviderAndProviderId(AuthProvider.GITHUB, "42")).thenReturn(Optional.of(existing));

        AuthResponse response = authService.loginWithOAuth2(AuthProvider.GITHUB, "42", "octo@example.com", "Octo");

        assertThat(response.user().id()).isEqualTo(existing.getId());
        verify(users, never()).save(any());
        verify(events, never()).publishEvent(any());
    }

    @Test
    void oauth2LoginNeverLinksToExistingEmailAccount() {
        when(users.findByProviderAndProviderId(AuthProvider.GITHUB, "99")).thenReturn(Optional.empty());
        when(users.existsByEmail("alice@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.loginWithOAuth2(AuthProvider.GITHUB, "99", "alice@example.com", "Mallory"))
                .isInstanceOf(EmailAlreadyRegisteredException.class);
    }

    @Test
    void timingGuardHashIsComputedLazily() {
        assertThat(ReflectionTestUtils.getField(authService, "timingGuardHash")).isNull();
        when(users.findByUsernameIgnoreCase("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("ghost", null, "whatever-pass")))
                .isInstanceOf(InvalidCredentialsException.class);
        assertThat(ReflectionTestUtils.getField(authService, "timingGuardHash")).isNotNull();
    }
}
