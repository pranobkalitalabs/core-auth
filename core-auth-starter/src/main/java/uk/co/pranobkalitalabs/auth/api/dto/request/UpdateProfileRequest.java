package uk.co.pranobkalitalabs.auth.api.dto.request;

import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import uk.co.pranobkalitalabs.auth.service.UsernamePolicy;

/**
 * Body of {@code PATCH /v1/auth/me}. Every field is optional; {@code null} means "leave unchanged".
 *
 * @param nationality ISO 3166-1 alpha-2 country code, e.g. {@code GB}
 */
public record UpdateProfileRequest(
        @Size(max = 200) String fullName,
        @Pattern(regexp = UsernamePolicy.REGEX, message = UsernamePolicy.MESSAGE) String username,
        @Past LocalDate dateOfBirth,
        @Pattern(regexp = "^[A-Za-z]{2}$", message = "must be an ISO 3166-1 alpha-2 country code") String nationality) {
}
