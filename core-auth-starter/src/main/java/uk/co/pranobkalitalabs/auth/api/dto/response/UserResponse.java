package uk.co.pranobkalitalabs.auth.api.dto.response;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import uk.co.pranobkalitalabs.auth.domain.entity.UserAccount;
import uk.co.pranobkalitalabs.auth.domain.enums.AuthProvider;
import uk.co.pranobkalitalabs.auth.domain.enums.KycStatus;
import uk.co.pranobkalitalabs.auth.domain.enums.Role;

/** Public view of a user's profile. Never contains the password hash. */
public record UserResponse(
        UUID id,
        String email,
        String username,
        String fullName,
        LocalDate dateOfBirth,
        String nationality,
        KycStatus kycStatus,
        Instant kycVerifiedAt,
        AuthProvider provider,
        Role role,
        Instant createdAt) {

    public static UserResponse from(UserAccount user) {
        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getUsername(),
                user.getFullName(),
                user.getDateOfBirth(),
                user.getNationality(),
                user.getKycStatus(),
                user.getKycVerifiedAt(),
                user.getProvider(),
                user.getRole(),
                user.getCreatedAt());
    }
}
