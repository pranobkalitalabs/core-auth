# 03 — Extending `core-auth`

`core-auth-starter` is designed to be extended cleanly without forking the library.

---

## 1. Listen to Domain Events (`@EventListener`)

`core-auth` publishes three Spring `ApplicationEvent` subclasses (extending `CoreAuthEvent`):
- `UserRegisteredEvent` (`userId`, `email`, `username`, `provider`, `occurredAt`)
- `ProfileUpdatedEvent` (`userId`, `email`, `occurredAt`)
- `KycStatusChangedEvent` (`userId`, `email`, `previousStatus`, `newStatus`, `reason`, `isVerified()`, `occurredAt`)

Use `@TransactionalEventListener` when your listener writes to another table or sends a notification after the auth transaction commits:

```java
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import uk.co.pranobkalitalabs.auth.domain.event.KycStatusChangedEvent;
import uk.co.pranobkalitalabs.auth.domain.event.UserRegisteredEvent;

@Component
public class HostAuthEventListener {

    @EventListener
    public void onUserRegistered(UserRegisteredEvent event) {
        // e.g. send welcome email or create default workspace
    }

    @TransactionalEventListener
    public void onKycStatusChanged(KycStatusChangedEvent event) {
        if (event.isVerified()) {
            // e.g. record KYC_VERIFIED message in user's inbox or enable trading
        } else {
            // e.g. record KYC_REJECTED message with event.getReason()
        }
    }
}
```

---

## 2. Override Any Auto-Configured Bean (`@ConditionalOnMissingBean`)

Every bean in `CoreAuthAutoConfiguration` uses `@ConditionalOnMissingBean`. Declare your own `@Bean` of the same type to customize behavior:

```java
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class CustomAuthConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }
}
```

Overridable beans include:
- `PasswordEncoder`
- `JwtService` & `JwtDecoder`
- `AuthService` & `KycService`
- `AuthController` & `CoreAuthExceptionHandler`
- `OAuth2LoginSuccessHandler`
- `SecurityFilterChain`

To disable the starter completely (e.g., in a slice test), set `core-auth.enabled=false`.

---

## 3. Integrating with an Existing `users` Table

If your host application already manages a `users` table via its own Flyway migrations (e.g., `V1`–`V5`), disable the starter's bundled migration:

```yaml
core-auth:
  flyway:
    enabled: false
```

Ensure your existing `users` table columns match `UserAccount` (specifically `nationality VARCHAR(2)`, `kyc_status`, `kyc_verified_at`, `username`, `date_of_birth`, `provider`, `provider_id`, `role`, `created_at`).
