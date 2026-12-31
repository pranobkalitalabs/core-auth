package uk.co.pranobkalitalabs.auth.api.dto.request;

import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Optional body of {@code POST /v1/auth/me/kyc}. Any non-null field is saved to the profile before the
 * automated check runs; missing fields are taken from the existing profile.
 */
public record KycRequest(
        @Size(max = 200) String fullName,
        @Past LocalDate dateOfBirth,
        @Pattern(regexp = "^[A-Za-z]{2}$", message = "must be an ISO 3166-1 alpha-2 country code") String nationality) {

    public static KycRequest empty() {
        return new KycRequest(null, null, null);
    }
}
