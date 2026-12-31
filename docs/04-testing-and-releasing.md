# 04 — Testing & Publishing Guide

---

## 1. Running the Automated Test Suite

Requires **Java 21+**, **Maven 3.9+**, and **Docker** (for Testcontainers PostgreSQL 16).

```bash
# Run all unit tests (core-auth-starter) + Testcontainers integration tests (core-auth-server)
mvn test

# Fast unit tests only (no Docker required)
mvn '-Dtest=*UnitTest' test

# Install core-auth-starter into your local ~/.m2 for local multi-repo development
mvn clean install
```

### What Is Tested
- **`core-auth-starter` Unit Tests**:
  - `CoreAuthAutoConfigurationUnitTest` (`ApplicationContextRunner` verifying conditional beans, `core-auth.enabled=false`, and custom bean overrides)
  - `AuthServiceUnitTest` (registration, username uniqueness, email/username login, profile updates, OAuth2 linking, events)
  - `KycServiceUnitTest` (18+ approval, underage rejection, incomplete profile `422`, state lock)
  - `JwtServiceUnitTest` (HS256 signing, issuer & TTL validation)
  - `OAuth2LoginSuccessHandlerUnitTest` (redirect `#token=<jwt>` generation)
- **`core-auth-server` Integration Tests (`CoreAuthServerIntegrationTest`)**:
  - 7 full-stack REST Assured 6 tests against a real ephemeral `postgres:16-alpine` Testcontainer running Flyway `V100__core_auth_init.sql`.

---

## 2. Publishing Releases

### A. Docker Hub (Automated via GitHub Actions)
1. In your GitHub repo **Settings → Secrets and variables → Actions**, add:
   - `DOCKERHUB_USERNAME` (e.g., `pranobkalitalabs`)
   - `DOCKERHUB_TOKEN` (Docker Hub Personal Access Token)
2. Tag and push a release:
   ```bash
   git tag v0.1.0
   git push origin v0.1.0
   ```
3. `.github/workflows/release.yml` runs `mvn -B test`, then builds and pushes multi-arch (`linux/amd64`, `linux/arm64`) images to `pranobkalitalabs/core-auth-server:0.1.0` and `:latest`.

### B. JitPack (Zero-Config Public Maven Hosting)
Once the repo is public on GitHub and tagged (`v0.1.0`), visit `https://jitpack.io/#pranobkalitalabs/core-auth` — JitPack uses `jitpack.yml` to build and serve `com.github.pranobkalitalabs.core-auth:core-auth-starter:v0.1.0` automatically.

### C. Maven Central (`uk.co.pranobkalitalabs`)
1. Verify namespace `uk.co.pranobkalitalabs` on `central.sonatype.com` via a DNS TXT record on `pranobkalitalabs.co.uk`.
2. Configure your Sonatype Central token (`<id>central</id>`) in `~/.m2/settings.xml` and your GPG signing key.
3. Deploy `core-auth-starter` with the built-in `release` profile:
   ```bash
   mvn -P release -pl core-auth-starter -am clean deploy
   ```
