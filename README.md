# core-auth

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Java 21](https://img.shields.io/badge/Java-21%2B-orange.svg)](https://adoptium.net/)
[![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4.0.5-brightgreen.svg)](https://spring.io/projects/spring-boot)

Plug-and-play authentication for **Spring Boot 4** (Java 21+, PostgreSQL 16, Flyway, Spring Security 7).

Use it in two ways:
- **`core-auth-starter`** — drop a single Maven dependency into your Spring Boot app for `/v1/auth/**`, HS256 JWTs, username/email login, profile management, automated 18+ KYC, optional Google/GitHub OAuth2, and Spring domain events.
- **`core-auth-server`** — run it standalone via Docker Hub (`pranobkalitalabs/core-auth-server`).

---

## Documentation

| Document | What It Covers |
| --- | --- |
| [01 — Getting Started & Configuration](docs/01-getting-started.md) | Maven Central / JitPack setup, full `core-auth.*` configuration table (JWT, KYC, CORS, Flyway, OAuth2), and Docker Hub / Compose quickstart |
| [02 — Architecture & API Reference](docs/02-architecture-and-api.md) | Architecture & Event Flow diagram, PostgreSQL schema ER diagram (`V100+`), KYC state machine, REST endpoints, and RFC 7807 error matrix |
| [03 — Extending `core-auth`](docs/03-extending-core-auth.md) | Listening to `UserRegisteredEvent` / `KycStatusChangedEvent`, overriding beans with `@ConditionalOnMissingBean`, and integrating with existing databases |
| [04 — Testing & Publishing Guide](docs/04-testing-and-releasing.md) | Running unit + Testcontainers suites, installing to `~/.m2`, and publishing to Docker Hub, JitPack, and Maven Central (`uk.co.pranobkalitalabs`) |

---

## 30-Second Quickstart

### Maven Starter (`pom.xml`)

```xml
<dependency>
    <groupId>uk.co.pranobkalitalabs</groupId>
    <artifactId>core-auth-starter</artifactId>
    <version>0.1.0</version>
</dependency>
```

### Standalone Docker Stack

```bash
cp .env.example .env
# Set POSTGRES_PASSWORD and CORE_AUTH_JWT_SECRET (min 32 bytes)
docker compose up --build
# Swagger UI: http://localhost:8080/swagger-ui.html
```

### Build & Test Locally

```bash
mvn test
```

---

## Project Structure

```text
core-auth/
├── pom.xml                       # Multi-module parent POM (JitPack & Maven Central ready)
├── core-auth-starter/            # Reusable Spring Boot 4 starter JAR
├── core-auth-server/             # Thin runnable server + multi-stage Dockerfile
├── docs/                         # Setup, architecture, extension & publishing guides
├── docker-compose.yml            # PostgreSQL 16 + core-auth-server local stack
├── .env.example                  # Environment variable template (zero secrets)
├── jitpack.yml                   # JitPack build configuration (Java 21)
├── .github/workflows/            # CI (mvn test + Docker build) & Docker Hub release (v* tags)
└── LICENSE                       # MIT License
```

## License

Released under the [MIT License](LICENSE).
