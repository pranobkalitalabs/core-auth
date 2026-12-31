package uk.co.pranobkalitalabs.auth.service;

import static uk.co.pranobkalitalabs.auth.service.UsernamePolicy.trimToNull;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;
import uk.co.pranobkalitalabs.auth.api.dto.request.KycRequest;
import uk.co.pranobkalitalabs.auth.api.dto.response.KycResponse;
import uk.co.pranobkalitalabs.auth.domain.entity.UserAccount;
import uk.co.pranobkalitalabs.auth.domain.enums.KycStatus;
import uk.co.pranobkalitalabs.auth.domain.event.KycStatusChangedEvent;
import uk.co.pranobkalitalabs.auth.domain.exception.KycStateConflictException;
import uk.co.pranobkalitalabs.auth.domain.exception.KycValidationException;
import uk.co.pranobkalitalabs.auth.domain.exception.UserNotFoundException;
import uk.co.pranobkalitalabs.auth.repository.UserAccountRepository;

/**
 * Automated age-based KYC: {@code UNVERIFIED -> VERIFIED} if the applicant is at least {@code minimumAge}
 * years old, otherwise {@code UNVERIFIED -> REJECTED}. Publishes {@link KycStatusChangedEvent}.
 */
public class KycService {

    private static final Set<String> ISO_COUNTRIES = Set.of(Locale.getISOCountries());

    private final UserAccountRepository users;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final int minimumAge;

    public KycService(UserAccountRepository users, ApplicationEventPublisher events, Clock clock, int minimumAge) {
        if (minimumAge < 0) {
            throw new IllegalArgumentException("minimumAge must be >= 0");
        }
        this.users = Objects.requireNonNull(users);
        this.events = Objects.requireNonNull(events);
        this.clock = Objects.requireNonNull(clock);
        this.minimumAge = minimumAge;
    }

    @Transactional
    public KycResponse submit(UUID userId, KycRequest request) {
        KycRequest body = request == null ? KycRequest.empty() : request;
        UserAccount user = users.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));

        KycStatus previous = user.getKycStatus();
        if (previous != KycStatus.UNVERIFIED) {
            throw new KycStateConflictException("KYC has already been processed (status " + previous + ").");
        }

        applySubmittedData(user, body);
        validateCompleteness(user);

        LocalDate today = LocalDate.now(clock);
        int age = Period.between(user.getDateOfBirth(), today).getYears();
        KycStatus decision = age >= minimumAge ? KycStatus.VERIFIED : KycStatus.REJECTED;
        String reason = decision == KycStatus.REJECTED
                ? "Applicant must be at least " + minimumAge + " years old."
                : null;

        user.applyKycDecision(decision, clock.instant());
        user = users.save(user);

        events.publishEvent(new KycStatusChangedEvent(this, user.getId(), user.getEmail(), previous, decision, reason, clock.instant()));
        return new KycResponse(user.getKycStatus(), user.getKycVerifiedAt(), reason);
    }

    public int getMinimumAge() {
        return minimumAge;
    }

    private static void applySubmittedData(UserAccount user, KycRequest body) {
        String fullName = trimToNull(body.fullName());
        if (fullName != null) {
            user.setFullName(fullName);
        }
        if (body.dateOfBirth() != null) {
            user.setDateOfBirth(body.dateOfBirth());
        }
        if (body.nationality() != null) {
            user.setNationality(body.nationality().trim().toUpperCase(Locale.ROOT));
        }
    }

    private void validateCompleteness(UserAccount user) {
        List<String> missing = new ArrayList<>();
        if (trimToNull(user.getFullName()) == null) {
            missing.add("fullName");
        }
        if (user.getDateOfBirth() == null) {
            missing.add("dateOfBirth");
        }
        if (user.getNationality() == null) {
            missing.add("nationality");
        }
        if (!missing.isEmpty()) {
            throw new KycValidationException("Profile is incomplete; missing: " + String.join(", ", missing) + ".");
        }
        if (!ISO_COUNTRIES.contains(user.getNationality())) {
            throw new KycValidationException("'" + user.getNationality() + "' is not a known ISO 3166-1 alpha-2 country code.");
        }
        if (user.getDateOfBirth().isAfter(LocalDate.now(clock))) {
            throw new KycValidationException("dateOfBirth must be in the past.");
        }
    }
}
