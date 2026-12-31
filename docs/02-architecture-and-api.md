# 02 — Architecture, Schema & API Reference

This document explains how **`core-auth`** works internally — its auto-configuration wiring, database schema, KYC state machine, REST endpoints, and RFC 7807 error contracts.

---

## 1. Architecture & Event Flow

```mermaid
flowchart LR
    Client["Web / Mobile / API Client"]
    Starter["core-auth-starter<br/>SecurityFilterChain + AuthController<br/>AuthService + KycService + JwtService"]
    DB[("PostgreSQL 16<br/>users (V100+)")]
    Host["Host App Listeners<br/>(e.g. ledger-api)<br/>@EventListener / @TransactionalEventListener"]

    Client -->|"POST /v1/auth/register, /login, /me, /me/kyc"| Starter
    Starter -->|"JPA + Flyway"| DB
    Starter -->|"HS256 Bearer JWT / RFC 7807 ProblemDetail"| Client
    Starter -.->|"UserRegisteredEvent<br/>ProfileUpdatedEvent<br/>KycStatusChangedEvent"| Host
```

### How Auto-Configuration Avoids Clashing with Host Apps
- **`AutoConfigurationPackages.register(...)`**: Registers `UserAccount` and `UserAccountRepository` packages *without* using `@EntityScan` or `@EnableJpaRepositories`, so the host app's own entities and repositories continue to be scanned normally.
- **`V100__core_auth_init.sql`**: Lives under `classpath:db/auth-migration` and starts at version `100` so host app migrations (`V1`–`V99`) never collide.
- **`@ConditionalOnMissingBean`**: Every bean in `CoreAuthAutoConfiguration` backs off automatically if the host app declares its own replacement.

---

## 2. Database Schema (`V100__core_auth_init.sql`)

```mermaid
erDiagram
    USERS {
        uuid id PK
        varchar_320 email "UNIQUE (case-insensitive)"
        varchar_30 username "UNIQUE (case-insensitive, nullable)"
        varchar_100 password_hash "BCrypt (nullable for OAuth2)"
        varchar_200 full_name
        date date_of_birth
        varchar_2 nationality "ISO 3166-1 alpha-2"
        varchar_20 kyc_status "UNVERIFIED | VERIFIED | REJECTED"
        timestamptz kyc_verified_at
        varchar_20 provider "LOCAL | GOOGLE | GITHUB"
        varchar_255 provider_id
        varchar_20 role "USER | ADMIN"
        timestamptz created_at
    }
```

---

## 3. Automated KYC State Machine

```mermaid
stateDiagram-v2
    [*] --> UNVERIFIED : User registers
    UNVERIFIED --> VERIFIED : POST /v1/auth/me/kyc (age >= 18 + nationality)
    UNVERIFIED --> REJECTED : POST /v1/auth/me/kyc (underage)
    REJECTED --> VERIFIED : Re-submit after correcting profile (age >= 18)
```

Once `kyc_status` reaches `VERIFIED`, identity fields (`dateOfBirth`, `nationality`) are locked against modification to preserve KYC audit integrity.

---

## 4. REST API Reference (`/v1/auth`)

| Method | Path | Auth | Success Status | Description |
| --- | --- | --- | --- | --- |
| `GET` | `/v1/auth/username-available?username=...` | Public | `200 OK` | Returns `{ "username": "...", "available": true\|false }` |
| `POST` | `/v1/auth/register` | Public | `201 Created` | Creates local BCrypt user, publishes `UserRegisteredEvent`, returns `AuthResponse` (`accessToken`, `tokenType`, `expiresIn`, `expiresAt`, `user`) |
| `POST` | `/v1/auth/login` | Public | `200 OK` | Authenticates via `identifier` (email **or** username) or legacy `email` + `password`; returns `AuthResponse` |
| `GET` | `/v1/auth/me` | Bearer JWT | `200 OK` | Returns authenticated `UserResponse` |
| `PATCH` | `/v1/auth/me` | Bearer JWT | `200 OK` | Updates `fullName`, `username`, `dateOfBirth`, `nationality`; publishes `ProfileUpdatedEvent` |
| `POST` | `/v1/auth/me/kyc` | Bearer JWT | `200 OK` | Runs 18+ KYC check, publishes `KycStatusChangedEvent`, returns `KycResponse` (`kycStatus`, `kycVerifiedAt`, `reason`) |

---

## 5. RFC 7807 `ProblemDetail` Error Matrix

All error responses use `Content-Type: application/problem+json`:

| HTTP Status | Trigger |
| --- | --- |
| `400 Bad Request` | Bean validation failure, invalid username format, or malformed JSON |
| `401 Unauthorized` | Missing/expired/invalid JWT or wrong login credentials |
| `403 Forbidden` | Authenticated user lacks required authority |
| `404 Not Found` | User record no longer exists |
| `409 Conflict` | Duplicate email, duplicate username, or illegal KYC state transition |
| `422 Unprocessable Entity` | Incomplete KYC fields (missing `dateOfBirth` or `nationality`) |
