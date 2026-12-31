package uk.co.pranobkalitalabs.auth.api.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import uk.co.pranobkalitalabs.auth.api.dto.request.KycRequest;
import uk.co.pranobkalitalabs.auth.api.dto.request.LoginRequest;
import uk.co.pranobkalitalabs.auth.api.dto.request.RegisterRequest;
import uk.co.pranobkalitalabs.auth.api.dto.request.UpdateProfileRequest;
import uk.co.pranobkalitalabs.auth.api.dto.response.AuthResponse;
import uk.co.pranobkalitalabs.auth.api.dto.response.KycResponse;
import uk.co.pranobkalitalabs.auth.api.dto.response.UserResponse;
import uk.co.pranobkalitalabs.auth.api.dto.response.UsernameAvailabilityResponse;
import uk.co.pranobkalitalabs.auth.domain.exception.InvalidCredentialsException;
import uk.co.pranobkalitalabs.auth.service.AuthService;
import uk.co.pranobkalitalabs.auth.service.KycService;
import uk.co.pranobkalitalabs.auth.service.UsernamePolicy;

/** REST API under {@code /v1/auth}. Errors are rendered as RFC 7807 {@code ProblemDetail}. */
@RestController
@RequestMapping(path = "/v1/auth", produces = MediaType.APPLICATION_JSON_VALUE)
public class AuthController {

    private final AuthService authService;
    private final KycService kycService;

    public AuthController(AuthService authService, KycService kycService) {
        this.authService = authService;
        this.kycService = kycService;
    }

    /** Public. Case-insensitive check. */
    @GetMapping("/username-available")
    public UsernameAvailabilityResponse usernameAvailable(
            @RequestParam @NotBlank @Pattern(regexp = UsernamePolicy.REGEX, message = UsernamePolicy.MESSAGE) String username) {
        return new UsernameAvailabilityResponse(username, authService.isUsernameAvailable(username));
    }

    /** Public. Creates an account and returns a JWT. */
    @PostMapping(path = "/register", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    /** Public. {@code identifier} may be an email or a username. */
    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return authService.getProfile(userId(jwt));
    }

    @PatchMapping(path = "/me", consumes = MediaType.APPLICATION_JSON_VALUE)
    public UserResponse updateMe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateProfileRequest request) {
        return authService.updateProfile(userId(jwt), request);
    }

    /** Runs the automated 18+ KYC check. The body is optional. */
    @PostMapping("/me/kyc")
    public KycResponse submitKyc(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody(required = false) KycRequest request) {
        return kycService.submit(userId(jwt), request);
    }

    private static UUID userId(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) {
            throw new InvalidCredentialsException();
        }
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException ex) {
            throw new InvalidCredentialsException();
        }
    }
}
