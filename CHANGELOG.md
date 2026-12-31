# Changelog

All notable changes to **`core-auth`** will be documented in this file.
The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [0.1.0] — Unreleased

### Added
- Multi-module Maven project (`uk.co.pranobkalitalabs:core-auth-starter` + `core-auth-server`) for Java 21 & Spring Boot 4.0.5.
- Plug-and-play `@AutoConfiguration` with `@ConditionalOnMissingBean` and `AutoConfigurationPackages.register(...)`.
- Local BCrypt registration and email-or-username login with HS256 Bearer JWTs.
- Public case-insensitive username availability check (`GET /v1/auth/username-available`).
- User profile management (`GET`/`PATCH /v1/auth/me`) and automated 18+ KYC verification state machine (`POST /v1/auth/me/kyc`).
- Optional Google & GitHub OAuth2 login (`OAuth2LoginSuccessHandler` redirecting with `#token=<jwt>`).
- Decoupled Spring domain events (`UserRegisteredEvent`, `ProfileUpdatedEvent`, `KycStatusChangedEvent`).
- Collision-free Flyway migration (`classpath:db/auth-migration/V100__core_auth_init.sql`) with `core-auth.flyway.enabled` toggle.
- Configurable CORS (`allowed-origins`, `allowed-headers`, `exposed-headers`, `allow-credentials`) and `public-paths`.
- Multi-stage `Dockerfile`, `docker-compose.yml`, GitHub Actions CI + multi-arch Docker Hub release workflow, JitPack config, and Maven Central release profile.
