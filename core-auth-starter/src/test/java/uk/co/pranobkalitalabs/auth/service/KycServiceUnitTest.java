package uk.co.pranobkalitalabs.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import uk.co.pranobkalitalabs.auth.api.dto.request.KycRequest;
import uk.co.pranobkalitalabs.auth.api.dto.response.KycResponse;
import uk.co.pranobkalitalabs.auth.domain.entity.UserAccount;
import uk.co.pranobkalitalabs.auth.domain.enums.KycStatus;
import uk.co.pranobkalitalabs.auth.domain.event.KycStatusChangedEvent;
import uk.co.pranobkalitalabs.auth.domain.exception.KycStateConflictException;
import uk.co.pranobkalitalabs.auth.domain.exception.KycValidationException;
import uk.co.pranobkalitalabs.auth.repository.UserAccountRepository;
import uk.co.pranobkalitalabs.auth.support.TestUsers;

@ExtendWith(MockitoExtension.class)
class KycServiceUnitTest {

    private static final Instant NOW = Instant.parse("2026-06-01T12:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 6, 1);

    @Mock
    private UserAccountRepository users;

    @Mock
    private ApplicationEventPublisher events;

    private KycService kycService;
    private UserAccount user;

    @BeforeEach
    void setUp() {
        kycService = new KycService(users, events, Clock.fixed(NOW, ZoneOffset.UTC), 18);
        user = TestUsers.local("kyc@example.com", null, "hash");
        user.setFullName(null);
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
    }

    private void saveReturnsArgument() {
        when(users.save(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void adultIsVerified() {
        saveReturnsArgument();

        KycResponse response = kycService.submit(user.getId(), new KycRequest("Ada Lovelace", LocalDate.of(1990, 12, 10), "gb"));

        assertThat(response.kycStatus()).isEqualTo(KycStatus.VERIFIED);
        assertThat(response.kycVerifiedAt()).isEqualTo(NOW);
        assertThat(response.reason()).isNull();
        assertThat(user.getNationality()).isEqualTo("GB");

        ArgumentCaptor<KycStatusChangedEvent> event = ArgumentCaptor.forClass(KycStatusChangedEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().getPreviousStatus()).isEqualTo(KycStatus.UNVERIFIED);
        assertThat(event.getValue().getNewStatus()).isEqualTo(KycStatus.VERIFIED);
        assertThat(event.getValue().isVerified()).isTrue();
    }

    @Test
    void applicantTurning18TodayIsVerified() {
        saveReturnsArgument();

        KycResponse response = kycService.submit(user.getId(), new KycRequest("Birthday Person", TODAY.minusYears(18), "IE"));

        assertThat(response.kycStatus()).isEqualTo(KycStatus.VERIFIED);
    }

    @Test
    void minorIsRejected() {
        saveReturnsArgument();

        KycResponse response = kycService.submit(user.getId(),
                new KycRequest("Young Person", TODAY.minusYears(18).plusDays(1), "FR"));

        assertThat(response.kycStatus()).isEqualTo(KycStatus.REJECTED);
        assertThat(response.kycVerifiedAt()).isNull();
        assertThat(response.reason()).contains("18");

        ArgumentCaptor<KycStatusChangedEvent> event = ArgumentCaptor.forClass(KycStatusChangedEvent.class);
        verify(events).publishEvent(event.capture());
        assertThat(event.getValue().getNewStatus()).isEqualTo(KycStatus.REJECTED);
        assertThat(event.getValue().getReason()).isEqualTo(response.reason());
    }

    @Test
    void usesExistingProfileDataWhenBodyIsEmpty() {
        TestUsers.withIdentity(user, "Grace Hopper", LocalDate.of(1980, 1, 1), "US");
        saveReturnsArgument();

        assertThat(kycService.submit(user.getId(), null).kycStatus()).isEqualTo(KycStatus.VERIFIED);
    }

    @Test
    void incompleteProfileIsUnprocessable() {
        assertThatThrownBy(() -> kycService.submit(user.getId(), new KycRequest(null, LocalDate.of(1990, 1, 1), null)))
                .isInstanceOf(KycValidationException.class)
                .hasMessageContaining("fullName")
                .hasMessageContaining("nationality");
        verify(users, never()).save(any());
        verify(events, never()).publishEvent(any());
    }

    @Test
    void unknownCountryIsUnprocessable() {
        assertThatThrownBy(() -> kycService.submit(user.getId(), new KycRequest("Some One", LocalDate.of(1990, 1, 1), "XX")))
                .isInstanceOf(KycValidationException.class)
                .hasMessageContaining("XX");
    }

    @Test
    void cannotResubmitOnceDecided() {
        TestUsers.withIdentity(user, "Ada Lovelace", LocalDate.of(1990, 1, 1), "GB");
        user.applyKycDecision(KycStatus.VERIFIED, NOW);

        assertThatThrownBy(() -> kycService.submit(user.getId(), null))
                .isInstanceOf(KycStateConflictException.class);
    }
}
