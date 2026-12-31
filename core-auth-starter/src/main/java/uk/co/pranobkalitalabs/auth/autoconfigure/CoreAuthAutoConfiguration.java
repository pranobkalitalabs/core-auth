package uk.co.pranobkalitalabs.auth.autoconfigure;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.Location;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.flyway.autoconfigure.FlywayConfigurationCustomizer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.ImportBeanDefinitionRegistrar;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import uk.co.pranobkalitalabs.auth.api.advice.CoreAuthExceptionHandler;
import uk.co.pranobkalitalabs.auth.api.controller.AuthController;
import uk.co.pranobkalitalabs.auth.domain.entity.UserAccount;
import uk.co.pranobkalitalabs.auth.repository.UserAccountRepository;
import uk.co.pranobkalitalabs.auth.security.CoreAuthSecurityPaths;
import uk.co.pranobkalitalabs.auth.security.JwtService;
import uk.co.pranobkalitalabs.auth.security.OAuth2LoginSuccessHandler;
import uk.co.pranobkalitalabs.auth.security.ProblemDetailAccessDeniedHandler;
import uk.co.pranobkalitalabs.auth.security.ProblemDetailAuthenticationEntryPoint;
import uk.co.pranobkalitalabs.auth.service.AuthService;
import uk.co.pranobkalitalabs.auth.service.KycService;

/**
 * Auto-configuration for core-auth.
 *
 * <p>Every bean is {@link ConditionalOnMissingBean @ConditionalOnMissingBean}, so a host application can replace
 * any of them (e.g. its own {@link PasswordEncoder}, {@link AuthService} subclass or {@link SecurityFilterChain})
 * simply by declaring a bean of the same type.
 *
 * <p>Runs before Spring Boot's JPA and security auto-configurations so that core-auth's entity/repository packages
 * are registered for scanning (without hiding the host's own entities) and so that its security defaults win over
 * Boot's generated-password fallback.
 */
@AutoConfiguration(beforeName = {
        "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
        "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration",
        "org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration",
        "org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration",
        "org.springframework.boot.security.autoconfigure.web.servlet.ServletWebSecurityAutoConfiguration",
        "org.springframework.boot.security.autoconfigure.actuate.web.servlet.ManagementWebSecurityAutoConfiguration",
        "org.springframework.boot.security.oauth2.server.resource.autoconfigure.servlet.OAuth2ResourceServerAutoConfiguration",
        "org.springframework.boot.security.oauth2.client.autoconfigure.servlet.OAuth2ClientWebSecurityAutoConfiguration"
})
@ConditionalOnProperty(prefix = "core-auth", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(CoreAuthProperties.class)
@Import(CoreAuthAutoConfiguration.CoreAuthPackagesRegistrar.class)
public class CoreAuthAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    @ConditionalOnMissingBean
    public JwtService coreAuthJwtService(CoreAuthProperties properties, ObjectProvider<Clock> clock) {
        CoreAuthProperties.Jwt jwt = properties.getJwt();
        return new JwtService(jwt.getSecret(), jwt.getIssuer(), jwt.getTtl(), clock.getIfAvailable(Clock::systemUTC));
    }

    @Bean
    @ConditionalOnMissingBean
    public JwtDecoder coreAuthJwtDecoder(JwtService jwtService) {
        return jwtService.jwtDecoder();
    }

    @Bean
    @ConditionalOnMissingBean
    public AuthService coreAuthService(UserAccountRepository userAccountRepository, PasswordEncoder passwordEncoder,
                                       JwtService jwtService, ApplicationEventPublisher eventPublisher,
                                       ObjectProvider<Clock> clock) {
        return new AuthService(userAccountRepository, passwordEncoder, jwtService, eventPublisher,
                clock.getIfAvailable(Clock::systemUTC));
    }

    @Bean
    @ConditionalOnMissingBean
    public KycService coreAuthKycService(UserAccountRepository userAccountRepository, ApplicationEventPublisher eventPublisher,
                                         ObjectProvider<Clock> clock, CoreAuthProperties properties) {
        return new KycService(userAccountRepository, eventPublisher, clock.getIfAvailable(Clock::systemUTC),
                properties.getKyc().getMinimumAge());
    }

    /** Adds {@code classpath:db/auth-migration} next to the host's own Flyway locations. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({Flyway.class, FlywayConfigurationCustomizer.class})
    @ConditionalOnProperty(prefix = "core-auth.flyway", name = "enabled", havingValue = "true", matchIfMissing = true)
    static class CoreAuthFlywayConfiguration {

        @Bean
        @ConditionalOnMissingBean(name = "coreAuthFlywayConfigurationCustomizer")
        FlywayConfigurationCustomizer coreAuthFlywayConfigurationCustomizer(CoreAuthProperties properties) {
            return configuration -> {
                Set<Location> locations = new LinkedHashSet<>(Arrays.asList(configuration.getLocations()));
                locations.add(new Location(properties.getFlyway().getLocation()));
                configuration.locations(locations.toArray(Location[]::new));
            };
        }
    }

    /** HTTP layer: REST controller, ProblemDetail handlers and the JWT-based security filter chain. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @EnableWebSecurity
    static class CoreAuthWebConfiguration {

        @Bean
        @ConditionalOnMissingBean
        AuthController coreAuthController(AuthService authService, KycService kycService) {
            return new AuthController(authService, kycService);
        }

        @Bean
        @ConditionalOnMissingBean
        CoreAuthExceptionHandler coreAuthExceptionHandler() {
            return new CoreAuthExceptionHandler();
        }

        @Bean
        @ConditionalOnMissingBean
        ProblemDetailAuthenticationEntryPoint coreAuthAuthenticationEntryPoint() {
            return new ProblemDetailAuthenticationEntryPoint();
        }

        @Bean
        @ConditionalOnMissingBean
        ProblemDetailAccessDeniedHandler coreAuthAccessDeniedHandler() {
            return new ProblemDetailAccessDeniedHandler();
        }

        @Bean
        @ConditionalOnMissingBean
        @ConditionalOnClass(ClientRegistrationRepository.class)
        OAuth2LoginSuccessHandler coreAuthOAuth2LoginSuccessHandler(AuthService authService, CoreAuthProperties properties) {
            return new OAuth2LoginSuccessHandler(authService,
                    properties.getOauth2().getSuccessRedirectUri(), properties.getOauth2().getFailureRedirectUri());
        }

        @Bean
        @ConditionalOnMissingBean(SecurityFilterChain.class)
        SecurityFilterChain coreAuthSecurityFilterChain(HttpSecurity http, CoreAuthProperties properties,
                                                        JwtDecoder jwtDecoder,
                                                        ProblemDetailAuthenticationEntryPoint entryPoint,
                                                        ProblemDetailAccessDeniedHandler accessDeniedHandler,
                                                        ObjectProvider<ClientRegistrationRepository> clientRegistrations,
                                                        ObjectProvider<OAuth2LoginSuccessHandler> oauth2SuccessHandler) throws Exception {
            List<String> publicPaths = new ArrayList<>(CoreAuthSecurityPaths.DEFAULT_PUBLIC_PATHS);
            publicPaths.addAll(properties.getPublicPaths());
            String[] publicPatterns = publicPaths.toArray(String[]::new);

            http
                    .csrf(AbstractHttpConfigurer::disable)
                    .httpBasic(AbstractHttpConfigurer::disable)
                    .formLogin(AbstractHttpConfigurer::disable)
                    .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .authorizeHttpRequests(auth -> auth
                            .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                            .requestMatchers(publicPatterns).permitAll()
                            .anyRequest().authenticated())
                    .oauth2ResourceServer(resourceServer -> resourceServer
                            .jwt(jwt -> jwt.decoder(jwtDecoder).jwtAuthenticationConverter(jwtAuthenticationConverter()))
                            .authenticationEntryPoint(entryPoint)
                            .accessDeniedHandler(accessDeniedHandler))
                    .exceptionHandling(exceptions -> exceptions
                            .authenticationEntryPoint(entryPoint)
                            .accessDeniedHandler(accessDeniedHandler));

            CoreAuthProperties.Cors corsProps = properties.getCors();
            List<String> allowedOrigins = corsProps.getAllowedOrigins();
            if (allowedOrigins != null && !allowedOrigins.isEmpty()) {
                CorsConfiguration cors = new CorsConfiguration();
                cors.setAllowedOrigins(allowedOrigins);
                cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
                cors.setAllowedHeaders(
                        corsProps.getAllowedHeaders() != null && !corsProps.getAllowedHeaders().isEmpty()
                                ? corsProps.getAllowedHeaders()
                                : List.of("Authorization", "Content-Type"));
                if (corsProps.getExposedHeaders() != null && !corsProps.getExposedHeaders().isEmpty()) {
                    cors.setExposedHeaders(corsProps.getExposedHeaders());
                }
                cors.setAllowCredentials(corsProps.isAllowCredentials());
                cors.setMaxAge(3600L);
                UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
                source.registerCorsConfiguration("/**", cors);
                http.cors(c -> c.configurationSource(source));
            }

            // Google / GitHub login is only switched on when spring.security.oauth2.client.registration.* is configured.
            OAuth2LoginSuccessHandler successHandler = oauth2SuccessHandler.getIfAvailable();
            if (clientRegistrations.getIfAvailable() != null && successHandler != null) {
                http.oauth2Login(oauth2 -> oauth2.successHandler(successHandler));
            }
            return http.build();
        }

        private static JwtAuthenticationConverter jwtAuthenticationConverter() {
            JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
            authorities.setAuthoritiesClaimName(JwtService.CLAIM_ROLES);
            authorities.setAuthorityPrefix("ROLE_");
            JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
            converter.setJwtGrantedAuthoritiesConverter(authorities);
            return converter;
        }
    }

    /**
     * Adds core-auth's entity and repository packages to Spring Boot's auto-configuration packages. Unlike
     * {@code @EntityScan}/{@code @EnableJpaRepositories}, this keeps the host application's own entities and
     * repositories discoverable.
     */
    static class CoreAuthPackagesRegistrar implements ImportBeanDefinitionRegistrar {

        @Override
        public void registerBeanDefinitions(AnnotationMetadata metadata, BeanDefinitionRegistry registry) {
            AutoConfigurationPackages.register(registry,
                    UserAccount.class.getPackageName(),
                    UserAccountRepository.class.getPackageName());
        }
    }
}
