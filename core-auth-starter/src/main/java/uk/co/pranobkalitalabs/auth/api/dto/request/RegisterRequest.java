package uk.co.pranobkalitalabs.auth.api.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import uk.co.pranobkalitalabs.auth.service.UsernamePolicy;

/** Body of {@code POST /v1/auth/register}. {@code username} and {@code fullName} are optional. */
public record RegisterRequest(
        @NotBlank @Email @Size(max = 320) String email,
        @NotBlank @Size(min = 8, max = 128) String password,
        @Pattern(regexp = UsernamePolicy.REGEX, message = UsernamePolicy.MESSAGE) String username,
        @Size(max = 200) String fullName) {

    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", username=" + username + ", password=***]";
    }
}
