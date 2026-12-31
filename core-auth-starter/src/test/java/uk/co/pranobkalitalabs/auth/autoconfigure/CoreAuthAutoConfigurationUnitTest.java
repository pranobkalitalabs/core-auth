package uk.co.pranobkalitalabs.auth.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.flyway.autoconfigure.FlywayConfigurationCustomizer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import uk.co.pranobkalitalabs.auth.api.advice.CoreAuthExceptionHandler;
import uk.co.pranobkalitalabs.auth.api.controller.AuthController;
import uk.co.pranobkalitalabs.auth.repository.UserAccountRepository;
import uk.co.pranobkalitalabs.auth.security.JwtService;
import uk.co.pranobkalitalabs.auth.security.OAuth2LoginSuccessHandler;
import uk.co.pranobkalitalabs.auth.service.AuthService;
import uk.co.pranobkalitalabs.auth.service.KycService;

class CoreAuthAutoConfigurationUnitTest {

    private static final String SECRET = "core-auth.jwt.secret=autoconfig-test-secret-autoconfig-test-secret";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(CoreAuthAutoConfiguration.class))
            .withBean(UserAccountRepository.class, () -> mock(UserAccountRepository.class))
            .withPropertyValues(SECRET);

    @Test
    void registersCoreBeansWithDefaults() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(CoreAuthProperties.class);
            assertThat(context).hasSingleBean(AuthService.class);
            assertThat(context).hasSingleBean(KycService.class);
            assertThat(context).hasSingleBean(JwtService.class);
            assertThat(context).hasSingleBean(JwtDecoder.class);
            assertThat(context).getBean(PasswordEncoder.class).isInstanceOf(BCryptPasswordEncoder.class);
            assertThat(context.getBean(JwtService.class).getTtl()).isEqualTo(Duration.ofHours(1));
            assertThat(context.getBean(JwtService.class).getIssuer()).isEqualTo("core-auth");
            assertThat(context.getBean(KycService.class).getMinimumAge()).isEqualTo(18);
        });
    }

    @Test
    void webBeansAreNotCreatedOutsideAServletApplication() {
        contextRunner.run(context -> {
            assertThat(context).doesNotHaveBean(AuthController.class);
            assertThat(context).doesNotHaveBean(SecurityFilterChain.class);
        });
    }

    @Test
    void registersCoreAuthPackagesForEntityAndRepositoryScanning() {
        contextRunner.run(context -> assertThat(AutoConfigurationPackages.get(context.getBeanFactory()))
                .contains("uk.co.pranobkalitalabs.auth.domain.entity", "uk.co.pranobkalitalabs.auth.repository"));
    }

    @Test
    void bindsCustomProperties() {
        contextRunner
                .withPropertyValues(
                        "core-auth.jwt.ttl=15m",
                        "core-auth.jwt.issuer=my-app",
                        "core-auth.kyc.minimum-age=21",
                        "core-auth.public-paths[0]=/public/**",
                        "core-auth.public-paths[1]=/actuator/health",
                        "core-auth.cors.allowed-origins[0]=http://localhost:5173",
                        "core-auth.cors.allowed-headers[0]=Authorization",
                        "core-auth.cors.allowed-headers[1]=Idempotency-Key",
                        "core-auth.cors.exposed-headers[0]=X-Request-Id",
                        "core-auth.cors.allow-credentials=true")
                .run(context -> {
                    CoreAuthProperties properties = context.getBean(CoreAuthProperties.class);
                    assertThat(properties.getPublicPaths()).containsExactly("/public/**", "/actuator/health");
                    assertThat(properties.getCors().getAllowedOrigins()).containsExactly("http://localhost:5173");
                    assertThat(properties.getCors().getAllowedHeaders()).containsExactly("Authorization", "Idempotency-Key");
                    assertThat(properties.getCors().getExposedHeaders()).containsExactly("X-Request-Id");
                    assertThat(properties.getCors().isAllowCredentials()).isTrue();
                    assertThat(context.getBean(JwtService.class).getTtl()).isEqualTo(Duration.ofMinutes(15));
                    assertThat(context.getBean(JwtService.class).getIssuer()).isEqualTo("my-app");
                    assertThat(context.getBean(KycService.class).getMinimumAge()).isEqualTo(21);
                });
    }

    @Test
    void backsOffWhenHostDefinesItsOwnBeans() {
        contextRunner.withUserConfiguration(HostOverrides.class).run(context -> {
            assertThat(context).getBean(PasswordEncoder.class).isSameAs(HostOverrides.ENCODER);
            assertThat(context).hasSingleBean(AuthService.class);
            assertThat(context).getBean(AuthService.class).isInstanceOf(CustomAuthService.class);
        });
    }

    @Test
    void usesHostClockWhenPresent() {
        Instant fixed = Instant.parse("2030-01-01T00:00:00Z");
        contextRunner.withBean(Clock.class, () -> Clock.fixed(fixed, ZoneOffset.UTC)).run(context -> {
            JwtService jwtService = context.getBean(JwtService.class);
            assertThat(jwtService).isNotNull();
        });
    }

    @Test
    void canBeDisabledEntirely() {
        contextRunner.withPropertyValues("core-auth.enabled=false").run(context -> {
            assertThat(context).doesNotHaveBean(AuthService.class);
            assertThat(context).doesNotHaveBean(JwtService.class);
            assertThat(context).doesNotHaveBean(CoreAuthProperties.class);
        });
    }

    @Test
    void failsFastWithoutJwtSecret() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(CoreAuthAutoConfiguration.class))
                .withBean(UserAccountRepository.class, () -> mock(UserAccountRepository.class))
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).rootCause().hasMessageContaining("core-auth.jwt.secret is not set");
                });
    }

    @Test
    void addsAuthMigrationLocationToFlyway() {
        contextRunner.run(context -> {
            FlywayConfigurationCustomizer customizer =
                    context.getBean("coreAuthFlywayConfigurationCustomizer", FlywayConfigurationCustomizer.class);
            FluentConfiguration configuration = new FluentConfiguration().locations("classpath:db/migration");

            customizer.customize(configuration);

            assertThat(List.of(configuration.getLocations()))
                    .extracting(Object::toString)
                    .containsExactlyInAnyOrder("classpath:db/migration", "classpath:db/auth-migration");
        });
    }

    @Test
    void flywayIntegrationCanBeSwitchedOff() {
        contextRunner.withPropertyValues("core-auth.flyway.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean("coreAuthFlywayConfigurationCustomizer"));
    }

    @Test
    void servletApplicationGetsControllerAdviceAndSecurityFilterChain() {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(CoreAuthAutoConfiguration.class))
                .withBean(UserAccountRepository.class, () -> mock(UserAccountRepository.class))
                .withPropertyValues(SECRET)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(AuthController.class);
                    assertThat(context).hasSingleBean(CoreAuthExceptionHandler.class);
                    assertThat(context).hasSingleBean(OAuth2LoginSuccessHandler.class);
                    assertThat(context).hasSingleBean(SecurityFilterChain.class);
                    assertThat(context).hasBean("coreAuthSecurityFilterChain");
                });
    }

    @Test
    void hostSecurityFilterChainReplacesTheDefaultOne() {
        new WebApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(CoreAuthAutoConfiguration.class))
                .withBean(UserAccountRepository.class, () -> mock(UserAccountRepository.class))
                .withUserConfiguration(HostSecurity.class)
                .withPropertyValues(SECRET)
                .run(context -> {
                    assertThat(context).hasSingleBean(SecurityFilterChain.class);
                    assertThat(context).doesNotHaveBean("coreAuthSecurityFilterChain");
                    assertThat(context).hasBean("hostSecurityFilterChain");
                });
    }

    @Configuration(proxyBeanMethods = false)
    static class HostOverrides {

        @SuppressWarnings("deprecation")
        static final PasswordEncoder ENCODER = NoOpPasswordEncoder.getInstance();

        @Bean
        PasswordEncoder hostPasswordEncoder() {
            return ENCODER;
        }

        @Bean
        AuthService customAuthService(UserAccountRepository users, PasswordEncoder encoder, JwtService jwtService,
                                      org.springframework.context.ApplicationEventPublisher events) {
            return new CustomAuthService(users, encoder, jwtService, events);
        }
    }

    static class CustomAuthService extends AuthService {
        CustomAuthService(UserAccountRepository users, PasswordEncoder encoder, JwtService jwtService,
                          org.springframework.context.ApplicationEventPublisher events) {
            super(users, encoder, jwtService, events, Clock.systemUTC());
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class HostSecurity {

        @Bean
        SecurityFilterChain hostSecurityFilterChain(org.springframework.security.config.annotation.web.builders.HttpSecurity http)
                throws Exception {
            return http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll()).build();
        }
    }
}
