package uk.co.pranobkalitalabs.authserver;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import uk.co.pranobkalitalabs.auth.domain.enums.AuthProvider;
import uk.co.pranobkalitalabs.auth.domain.enums.KycStatus;
import uk.co.pranobkalitalabs.auth.domain.event.CoreAuthEvent;
import uk.co.pranobkalitalabs.auth.domain.event.KycStatusChangedEvent;
import uk.co.pranobkalitalabs.auth.domain.event.ProfileUpdatedEvent;
import uk.co.pranobkalitalabs.auth.domain.event.UserRegisteredEvent;
import uk.co.pranobkalitalabs.auth.repository.UserAccountRepository;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(CoreAuthServerIntegrationTest.EventCaptureConfig.class)
@TestPropertySource(properties = {
        "core-auth.jwt.secret=integration-test-jwt-secret-key-at-least-32-bytes!",
        "core-auth.jwt.issuer=core-auth-test",
        "core-auth.jwt.ttl=1h"
})
class CoreAuthServerIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    @LocalServerPort
    private int port;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private CapturedEvents capturedEvents;

    @BeforeEach
    void setUp() {
        RestAssured.port = port;
        RestAssured.baseURI = "http://localhost";
        userAccountRepository.deleteAll();
        capturedEvents.clear();
    }

    @Test
    void exposesActuatorHealthAndSwaggerOutOfTheBox() {
        given()
                .when().get("/actuator/health")
                .then()
                .statusCode(200)
                .body("status", equalTo("UP"));

        given()
                .when().get("/v3/api-docs")
                .then()
                .statusCode(200)
                .body("info.title", equalTo("core-auth API"));

        given()
                .redirects().follow(false)
                .when().get("/swagger-ui.html")
                .then()
                .statusCode(302)
                .header(HttpHeaders.LOCATION, containsString("/swagger-ui/index.html"));
    }

    @Test
    void usernameAvailabilityChecksCaseInsensitivelyAndValidatesFormat() {
        given()
                .queryParam("username", "Ada_Lovelace")
                .when().get("/v1/auth/username-available")
                .then()
                .statusCode(200)
                .body("username", equalTo("Ada_Lovelace"))
                .body("available", equalTo(true));

        register("ada@example.com", "strong-password-1", "Ada_Lovelace", "Ada Lovelace");

        given()
                .queryParam("username", "ada_lovelace")
                .when().get("/v1/auth/username-available")
                .then()
                .statusCode(200)
                .body("username", equalTo("ada_lovelace"))
                .body("available", equalTo(false));

        given()
                .queryParam("username", "ab")
                .when().get("/v1/auth/username-available")
                .then()
                .statusCode(400)
                .contentType(containsString(MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .body("status", equalTo(400));
    }

    @Test
    void registerAndLoginByUsernameEmailAndLegacyEmailFieldAndFiresEvent() {
        String registeredId = given()
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "email", "Alice@Example.com",
                        "password", "SuperSecret123!",
                        "username", "Alice_99",
                        "fullName", "Alice Smith"))
                .when().post("/v1/auth/register")
                .then()
                .statusCode(201)
                .body("tokenType", equalTo("Bearer"))
                .body("accessToken", notNullValue())
                .body("expiresIn", equalTo(3600))
                .body("user.email", equalTo("alice@example.com"))
                .body("user.username", equalTo("Alice_99"))
                .body("user.kycStatus", equalTo("UNVERIFIED"))
                .body("user.provider", equalTo("LOCAL"))
                .extract().path("user.id");

        // UserRegisteredEvent fired
        List<UserRegisteredEvent> regEvents = capturedEvents.ofType(UserRegisteredEvent.class);
        assertThat(regEvents).hasSize(1);
        assertThat(regEvents.getFirst().getUserId()).isEqualTo(UUID.fromString(registeredId));
        assertThat(regEvents.getFirst().getEmail()).isEqualTo("alice@example.com");
        assertThat(regEvents.getFirst().getUsername()).isEqualTo("Alice_99");
        assertThat(regEvents.getFirst().getProvider()).isEqualTo(AuthProvider.LOCAL);

        // Login with username (case-insensitive)
        given()
                .contentType(ContentType.JSON)
                .body(Map.of("identifier", "alice_99", "password", "SuperSecret123!"))
                .when().post("/v1/auth/login")
                .then()
                .statusCode(200)
                .body("accessToken", notNullValue())
                .body("user.id", equalTo(registeredId));

        // Login with email in identifier
        given()
                .contentType(ContentType.JSON)
                .body(Map.of("identifier", "ALICE@example.com", "password", "SuperSecret123!"))
                .when().post("/v1/auth/login")
                .then()
                .statusCode(200)
                .body("user.id", equalTo(registeredId));

        // Login with legacy email field
        given()
                .contentType(ContentType.JSON)
                .body(Map.of("email", "alice@example.com", "password", "SuperSecret123!"))
                .when().post("/v1/auth/login")
                .then()
                .statusCode(200)
                .body("user.id", equalTo(registeredId));

        // Duplicate email -> 409 ProblemDetail
        given()
                .contentType(ContentType.JSON)
                .body(Map.of("email", "alice@example.com", "password", "AnotherPass123!"))
                .when().post("/v1/auth/register")
                .then()
                .statusCode(409)
                .contentType(containsString(MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .body("type", equalTo("urn:core-auth:problem:email-already-registered"))
                .body("status", equalTo(409));

        // Wrong password -> 401 ProblemDetail
        given()
                .contentType(ContentType.JSON)
                .body(Map.of("identifier", "alice_99", "password", "WrongPassword!"))
                .when().post("/v1/auth/login")
                .then()
                .statusCode(401)
                .contentType(containsString(MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .body("type", equalTo("urn:core-auth:problem:invalid-credentials"))
                .body("status", equalTo(401));
    }

    @Test
    void profileGetAndPatchUpdateFieldsAndFireEvent() {
        String token = register("bob@example.com", "BobSecret123!", null, "Bob");

        given()
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .when().get("/v1/auth/me")
                .then()
                .statusCode(200)
                .body("email", equalTo("bob@example.com"))
                .body("username", nullValue())
                .body("fullName", equalTo("Bob"));

        given()
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "fullName", "Robert Builder",
                        "username", "bob_builder",
                        "dateOfBirth", "1992-04-15",
                        "nationality", "gb"))
                .when().patch("/v1/auth/me")
                .then()
                .statusCode(200)
                .body("fullName", equalTo("Robert Builder"))
                .body("username", equalTo("bob_builder"))
                .body("dateOfBirth", equalTo("1992-04-15"))
                .body("nationality", equalTo("GB"));

        List<ProfileUpdatedEvent> profileEvents = capturedEvents.ofType(ProfileUpdatedEvent.class);
        assertThat(profileEvents).hasSize(1);
        assertThat(profileEvents.getFirst().getChangedFields())
                .containsExactlyInAnyOrder("fullName", "username", "dateOfBirth", "nationality");
    }

    @Test
    void kycApprovesAdultFiresEventAndLocksIdentityFields() {
        String token = register("adult@example.com", "AdultPass123!", "adult_user", "Jane Adult");

        // Incomplete profile -> 422 ProblemDetail (empty body with application/json)
        given()
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(ContentType.JSON)
                .when().post("/v1/auth/me/kyc")
                .then()
                .statusCode(422)
                .contentType(containsString(MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .body("type", equalTo("urn:core-auth:problem:kyc-unprocessable"))
                .body("status", equalTo(422));

        // Submit valid 18+ KYC -> VERIFIED
        given()
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "fullName", "Jane Adult",
                        "dateOfBirth", LocalDate.now().minusYears(25).toString(),
                        "nationality", "GB"))
                .when().post("/v1/auth/me/kyc")
                .then()
                .statusCode(200)
                .body("kycStatus", equalTo("VERIFIED"))
                .body("kycVerifiedAt", notNullValue())
                .body("reason", nullValue());

        List<KycStatusChangedEvent> kycEvents = capturedEvents.ofType(KycStatusChangedEvent.class);
        assertThat(kycEvents).hasSize(1);
        assertThat(kycEvents.getFirst().getPreviousStatus()).isEqualTo(KycStatus.UNVERIFIED);
        assertThat(kycEvents.getFirst().getNewStatus()).isEqualTo(KycStatus.VERIFIED);
        assertThat(kycEvents.getFirst().isVerified()).isTrue();

        // Resubmitting KYC -> 409 ProblemDetail
        given()
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(ContentType.JSON)
                .when().post("/v1/auth/me/kyc")
                .then()
                .statusCode(409)
                .contentType(containsString(MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .body("type", equalTo("urn:core-auth:problem:kyc-state-conflict"));

        // Modifying locked identity fields after VERIFIED -> 409 ProblemDetail
        given()
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(ContentType.JSON)
                .body(Map.of("nationality", "US"))
                .when().patch("/v1/auth/me")
                .then()
                .statusCode(409)
                .contentType(containsString(MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .body("type", equalTo("urn:core-auth:problem:kyc-state-conflict"));
    }

    @Test
    void kycRejectsMinorAndFiresEvent() {
        String token = register("minor@example.com", "MinorPass123!", "young_user", "Tommy Minor");

        given()
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(ContentType.JSON)
                .body(Map.of(
                        "dateOfBirth", LocalDate.now().minusYears(16).toString(),
                        "nationality", "GB"))
                .when().post("/v1/auth/me/kyc")
                .then()
                .statusCode(200)
                .body("kycStatus", equalTo("REJECTED"))
                .body("kycVerifiedAt", nullValue())
                .body("reason", containsString("18"));

        List<KycStatusChangedEvent> kycEvents = capturedEvents.ofType(KycStatusChangedEvent.class);
        assertThat(kycEvents).hasSize(1);
        assertThat(kycEvents.getFirst().getPreviousStatus()).isEqualTo(KycStatus.UNVERIFIED);
        assertThat(kycEvents.getFirst().getNewStatus()).isEqualTo(KycStatus.REJECTED);
        assertThat(kycEvents.getFirst().isVerified()).isFalse();
        assertThat(kycEvents.getFirst().getReason()).contains("18");
    }

    @Test
    void protectedEndpointsReturn401ProblemDetailWhenUnauthenticatedOrInvalidToken() {
        // Missing token
        given()
                .when().get("/v1/auth/me")
                .then()
                .statusCode(401)
                .contentType(containsString(MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .header(HttpHeaders.WWW_AUTHENTICATE, equalTo("Bearer"))
                .body("type", equalTo("urn:core-auth:problem:unauthorized"))
                .body("title", equalTo("Unauthorized"))
                .body("status", equalTo(401))
                .body("instance", equalTo("/v1/auth/me"));

        // Invalid token
        given()
                .header(HttpHeaders.AUTHORIZATION, "Bearer not.a.valid.jwt")
                .when().get("/v1/auth/me")
                .then()
                .statusCode(401)
                .contentType(containsString(MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .header(HttpHeaders.WWW_AUTHENTICATE, containsString("invalid_token"))
                .body("type", equalTo("urn:core-auth:problem:invalid-token"))
                .body("status", equalTo(401))
                .body("instance", equalTo("/v1/auth/me"));
    }

    private String register(String email, String password, String username, String fullName) {
        Map<String, Object> payload = new java.util.LinkedHashMap<>();
        payload.put("email", email);
        payload.put("password", password);
        if (username != null) {
            payload.put("username", username);
        }
        if (fullName != null) {
            payload.put("fullName", fullName);
        }
        return given()
                .contentType(ContentType.JSON)
                .body(payload)
                .when().post("/v1/auth/register")
                .then()
                .statusCode(201)
                .extract().path("accessToken");
    }

    @TestConfiguration
    static class EventCaptureConfig {

        @Bean
        CapturedEvents capturedEvents() {
            return new CapturedEvents();
        }
    }

    static class CapturedEvents {
        private final List<CoreAuthEvent> events = new CopyOnWriteArrayList<>();

        @EventListener
        void on(CoreAuthEvent event) {
            events.add(event);
        }

        <T extends CoreAuthEvent> List<T> ofType(Class<T> type) {
            return events.stream().filter(type::isInstance).map(type::cast).toList();
        }

        void clear() {
            events.clear();
        }
    }
}
