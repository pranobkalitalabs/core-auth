package uk.co.pranobkalitalabs.auth.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import uk.co.pranobkalitalabs.auth.domain.enums.AuthProvider;
import uk.co.pranobkalitalabs.auth.domain.enums.KycStatus;
import uk.co.pranobkalitalabs.auth.domain.enums.Role;

/** A core-auth user, persisted in the {@code users} table (see {@code V100__core_auth_init.sql}). */
@Entity
@Table(name = "users")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Always stored lower-cased; unique. */
    @Column(nullable = false, length = 320)
    private String email;

    /** Optional, case preserved, unique case-insensitively. */
    @Column(length = 30)
    private String username;

    /** BCrypt hash; {@code null} for OAuth2-only accounts. */
    @Column(name = "password_hash", length = 100)
    private String passwordHash;

    @Column(name = "full_name", length = 200)
    private String fullName;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    /** ISO 3166-1 alpha-2 country code, upper-cased. */
    @Column(length = 2)
    private String nationality;

    @Enumerated(EnumType.STRING)
    @Column(name = "kyc_status", nullable = false, length = 20)
    private KycStatus kycStatus = KycStatus.UNVERIFIED;

    @Column(name = "kyc_verified_at")
    private Instant kycVerifiedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AuthProvider provider = AuthProvider.LOCAL;

    @Column(name = "provider_id")
    private String providerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role = Role.USER;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected UserAccount() {
        // for JPA
    }

    /** Creates an email/password account. */
    public static UserAccount local(String email, String username, String passwordHash, String fullName, Instant createdAt) {
        UserAccount user = new UserAccount();
        user.email = Objects.requireNonNull(email, "email");
        user.username = username;
        user.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        user.fullName = fullName;
        user.provider = AuthProvider.LOCAL;
        user.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        return user;
    }

    /** Creates an account backed by an external OAuth2 identity provider. */
    public static UserAccount federated(AuthProvider provider, String providerId, String email, String fullName, Instant createdAt) {
        UserAccount user = new UserAccount();
        user.provider = Objects.requireNonNull(provider, "provider");
        user.providerId = Objects.requireNonNull(providerId, "providerId");
        user.email = Objects.requireNonNull(email, "email");
        user.fullName = fullName;
        user.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        return user;
    }

    /** Applies a KYC decision. Guards the state machine. */
    public void applyKycDecision(KycStatus decision, Instant decidedAt) {
        if (!kycStatus.canTransitionTo(decision)) {
            throw new IllegalStateException("Illegal KYC transition " + kycStatus + " -> " + decision);
        }
        this.kycStatus = decision;
        this.kycVerifiedAt = decision == KycStatus.VERIFIED ? decidedAt : null;
    }

    public UUID getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }

    public String getNationality() {
        return nationality;
    }

    public void setNationality(String nationality) {
        this.nationality = nationality;
    }

    public KycStatus getKycStatus() {
        return kycStatus;
    }

    public Instant getKycVerifiedAt() {
        return kycVerifiedAt;
    }

    public AuthProvider getProvider() {
        return provider;
    }

    public String getProviderId() {
        return providerId;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = Objects.requireNonNull(role, "role");
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public String toString() {
        return "UserAccount[id=" + id + ", provider=" + provider + ", kycStatus=" + kycStatus + "]";
    }
}
