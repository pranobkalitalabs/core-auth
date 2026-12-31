package uk.co.pranobkalitalabs.auth.service;

import static uk.co.pranobkalitalabs.auth.service.UsernamePolicy.normalizeEmail;
import static uk.co.pranobkalitalabs.auth.service.UsernamePolicy.trimToNull;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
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

/**
 * Registration, login, profile management and OAuth2 account provisioning.
 *
 * <p>Registered by {@code CoreAuthAutoConfiguration} with {@code @ConditionalOnMissingBean}; host applications
 * can subclass and expose their own bean to customise behaviour.
 */
public class AuthService {

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    /** Hash compared against when the user does not exist, so response time does not reveal valid identifiers. */
    private volatile String timingGuardHash;

    public AuthService(UserAccountRepository users, PasswordEncoder passwordEncoder, JwtService jwtService,
                       ApplicationEventPublisher events, Clock clock) {
        this.users = Objects.requireNonNull(users);
        this.passwordEncoder = Objects.requireNonNull(passwordEncoder);
        this.jwtService = Objects.requireNonNull(jwtService);
        this.events = Objects.requireNonNull(events);
        this.clock = Objects.requireNonNull(clock);
    }

    @Transactional(readOnly = true)
    public boolean isUsernameAvailable(String username) {
        if (!UsernamePolicy.isValid(username)) {
            return false;
        }
        return !users.existsByUsernameIgnoreCase(username.trim());
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        String username = validatedUsername(request.username());

        if (users.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException();
        }
        if (username != null && users.existsByUsernameIgnoreCase(username)) {
            throw new UsernameUnavailableException(username);
        }

        UserAccount user = users.save(UserAccount.local(
                email, username, passwordEncoder.encode(request.password()), trimToNull(request.fullName()), clock.instant()));

        events.publishEvent(new UserRegisteredEvent(this, user.getId(), user.getEmail(), user.getUsername(),
                AuthProvider.LOCAL, clock.instant()));
        return issueToken(user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String identifier = request.resolvedIdentifier();
        if (identifier == null || identifier.isEmpty()) {
            throw new InvalidCredentialsException();
        }

        Optional<UserAccount> candidate = identifier.contains("@")
                ? users.findByEmail(normalizeEmail(identifier))
                : users.findByUsernameIgnoreCase(identifier);

        String storedHash = candidate.map(UserAccount::getPasswordHash).orElse(null);
        boolean matches = passwordEncoder.matches(request.password(), storedHash != null ? storedHash : timingGuardHash());
        if (storedHash == null || !matches) {
            throw new InvalidCredentialsException();
        }
        return issueToken(candidate.get());
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(UUID userId) {
        return UserResponse.from(requireUser(userId));
    }

    @Transactional
    public UserResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        UserAccount user = requireUser(userId);
        Set<String> changed = new LinkedHashSet<>();

        String fullName = trimToNull(request.fullName());
        String nationality = request.nationality() == null ? null : request.nationality().trim().toUpperCase(Locale.ROOT);
        LocalDate dateOfBirth = request.dateOfBirth();

        boolean identityChange = (fullName != null && !fullName.equals(user.getFullName()))
                || (dateOfBirth != null && !dateOfBirth.equals(user.getDateOfBirth()))
                || (nationality != null && !nationality.equals(user.getNationality()));
        if (identityChange && user.getKycStatus() == KycStatus.VERIFIED) {
            throw new KycStateConflictException(
                    "fullName, dateOfBirth and nationality are locked once KYC is VERIFIED.");
        }

        if (fullName != null && !fullName.equals(user.getFullName())) {
            user.setFullName(fullName);
            changed.add(ProfileUpdatedEvent.FULL_NAME);
        }
        if (dateOfBirth != null && !dateOfBirth.equals(user.getDateOfBirth())) {
            user.setDateOfBirth(dateOfBirth);
            changed.add(ProfileUpdatedEvent.DATE_OF_BIRTH);
        }
        if (nationality != null && !nationality.equals(user.getNationality())) {
            user.setNationality(nationality);
            changed.add(ProfileUpdatedEvent.NATIONALITY);
        }

        String username = validatedUsername(request.username());
        if (username != null && !username.equals(user.getUsername())) {
            boolean sameIgnoringCase = username.equalsIgnoreCase(user.getUsername());
            if (!sameIgnoringCase && users.existsByUsernameIgnoreCase(username)) {
                throw new UsernameUnavailableException(username);
            }
            user.setUsername(username);
            changed.add(ProfileUpdatedEvent.USERNAME);
        }

        if (!changed.isEmpty()) {
            user = users.save(user);
            events.publishEvent(new ProfileUpdatedEvent(this, user.getId(), user.getEmail(), changed, clock.instant()));
        }
        return UserResponse.from(user);
    }

    /**
     * Finds or provisions the account for an external identity and issues a token.
     *
     * <p>Accounts are never linked automatically by email: if the email belongs to another account,
     * {@link EmailAlreadyRegisteredException} is thrown so that a third party cannot take over an existing account.
     */
    @Transactional
    public AuthResponse loginWithOAuth2(AuthProvider provider, String providerId, String email, String fullName) {
        Objects.requireNonNull(provider, "provider");
        if (provider == AuthProvider.LOCAL || providerId == null || providerId.isBlank()) {
            throw new InvalidCredentialsException();
        }
        Optional<UserAccount> existing = users.findByProviderAndProviderId(provider, providerId);
        if (existing.isPresent()) {
            return issueToken(existing.get());
        }

        String normalizedEmail = normalizeEmail(email);
        if (normalizedEmail == null || normalizedEmail.isBlank()) {
            throw new InvalidCredentialsException();
        }
        if (users.existsByEmail(normalizedEmail)) {
            throw new EmailAlreadyRegisteredException();
        }

        UserAccount user = users.save(UserAccount.federated(provider, providerId, normalizedEmail, trimToNull(fullName), clock.instant()));
        events.publishEvent(new UserRegisteredEvent(this, user.getId(), user.getEmail(), null, provider, clock.instant()));
        return issueToken(user);
    }

    private AuthResponse issueToken(UserAccount user) {
        JwtService.IssuedToken token = jwtService.issue(user);
        return AuthResponse.bearer(token.value(), token.expiresInSeconds(), token.expiresAt(), UserResponse.from(user));
    }

    private UserAccount requireUser(UUID userId) {
        return users.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));
    }

    private static String validatedUsername(String raw) {
        if (raw == null) {
            return null;
        }
        String username = raw.trim();
        if (!UsernamePolicy.isValid(username)) {
            throw new InvalidUsernameException("Username " + UsernamePolicy.MESSAGE + ".");
        }
        return username;
    }

    private String timingGuardHash() {
        String hash = timingGuardHash;
        if (hash == null) {
            hash = passwordEncoder.encode(UUID.randomUUID().toString());
            timingGuardHash = hash;
        }
        return hash;
    }
}
