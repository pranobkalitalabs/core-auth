# 01 — Getting Started & Configuration (`core-auth`)

This guide covers installing **`core-auth-starter`** into your Spring Boot 4 project, configuring all `core-auth.*` properties, enabling Google/GitHub OAuth2, or running **`core-auth-server`** standalone via Docker Hub.

---

## 1. Plug-and-Play Maven Installation (`core-auth-starter`)

### Option A: Maven Central (Recommended)

```xml
<dependency>
    <groupId>uk.co.pranobkalitalabs</groupId>
    <artifactId>core-auth-starter</artifactId>
    <version>0.1.0</version>
</dependency>
```

### Option B: JitPack (Tags, Snapshots, or Commit Builds)

Add the JitPack repository to your `pom.xml`:

```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>
```

Then add the starter dependency:

```xml
<dependency>
    <groupId>com.github.pranobkalitalabs.core-auth</groupId>
    <artifactId>core-auth-starter</artifactId>
    <version>v0.1.0</version>
</dependency>
```

---

## 2. Minimal Configuration (`application.yml`)

Point your application at PostgreSQL 16 and supply a 32+ byte JWT signing secret via an environment variable:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/myapp
    username: myapp
    password: ${DB_PASSWORD}
  flyway:
    enabled: true

core-auth:
  jwt:
    # Generate with: openssl rand -base64 48
    secret: ${CORE_AUTH_JWT_SECRET}
    issuer: my-app
    ttl: 1h
  kyc:
    minimum-age: 18
  public-paths:
    - /actuator/health/**
    - /api/public/**
  cors:
    allowed-origins:
      - http://localhost:5173
    allowed-headers:
      - Authorization
      - Content-Type
      - Idempotency-Key
      - X-Request-Id
    exposed-headers:
      - X-Request-Id
      - Idempotency-Replayed
      - Location
    allow-credentials: true
```

Start your Spring Boot application — Flyway automatically runs `V100__core_auth_init.sql` alongside your own `db/migration` scripts and exposes all `/v1/auth/**` endpoints.

---

## 3. Optional: Enable Google / GitHub OAuth2 Login

Social login activates automatically when Spring Security OAuth2 client registrations are configured:

```yaml
spring:
  security:
    oauth2:
      client:
        registration:
          google:
            client-id: ${GOOGLE_CLIENT_ID}
            client-secret: ${GOOGLE_CLIENT_SECRET}
          github:
            client-id: ${GITHUB_CLIENT_ID}
            client-secret: ${GITHUB_CLIENT_SECRET}

core-auth:
  oauth2:
    success-redirect-uri: https://app.example.com/oauth2/callback
    failure-redirect-uri: https://app.example.com/login
```

On success, `OAuth2LoginSuccessHandler` redirects the browser to `https://app.example.com/oauth2/callback#token=<jwt>`.

---

## 4. Full Configuration Reference (`core-auth.*`)

| Property | Default | Description |
| --- | --- | --- |
| `core-auth.enabled` | `true` | Master toggle to enable or disable auto-configuration |
| `core-auth.jwt.secret` | *(required)* | HMAC-SHA256 signing secret (minimum 32 bytes; inject via `CORE_AUTH_JWT_SECRET`) |
| `core-auth.jwt.issuer` | `core-auth` | Expected `iss` claim; tokens with another issuer are rejected |
| `core-auth.jwt.ttl` | `1h` | Access token lifetime (`Duration`, e.g., `30m`, `2h`) |
| `core-auth.kyc.minimum-age` | `18` | Minimum age in whole years required for automated KYC approval |
| `core-auth.public-paths` | `[]` | Extra unauthenticated Ant path patterns (appended to `/v1/auth/register`, `/login`, `/username-available`, `/oauth2/**`) |
| `core-auth.flyway.enabled` | `true` | Set to `false` if your host app already manages its own `users` table migration |
| `core-auth.flyway.location` | `classpath:db/auth-migration` | Classpath location for starter Flyway scripts (`V100+`) |
| `core-auth.oauth2.success-redirect-uri` | `/` | Frontend URL where `#token=<jwt>` is appended after social login |
| `core-auth.oauth2.failure-redirect-uri` | `/` | Frontend URL where `#error=<code>` is appended on social login failure |
| `core-auth.cors.allowed-origins` | `[]` | Allowed browser origins; empty disables starter CORS |
| `core-auth.cors.allowed-headers` | `Authorization, Content-Type` | Allowed request headers |
| `core-auth.cors.exposed-headers` | `[]` | Response headers exposed to browser JavaScript |
| `core-auth.cors.allow-credentials` | `false` | Sends `Access-Control-Allow-Credentials: true` when enabled |

---

## 5. Standalone Docker Hub Quickstart (`core-auth-server`)

### Option A: `docker compose` (Postgres 16 + Server)

```bash
git clone https://github.com/pranobkalitalabs/core-auth.git
cd core-auth

cp .env.example .env
# Edit .env and set POSTGRES_PASSWORD and CORE_AUTH_JWT_SECRET (min 32 bytes)

docker compose up --build
```

Open:
- **Swagger UI**: `http://localhost:8080/swagger-ui.html`
- **Health Check**: `http://localhost:8080/actuator/health`

### Option B: Run Directly from Docker Hub (`docker run`)

```bash
docker run -d \
  --name core-auth-server \
  -p 8080:8080 \
  -e SPRING_DATASOURCE_URL="jdbc:postgresql://host.docker.internal:5432/core_auth" \
  -e SPRING_DATASOURCE_USERNAME="core_auth" \
  -e SPRING_DATASOURCE_PASSWORD="<your-db-password>" \
  -e CORE_AUTH_JWT_SECRET="$(openssl rand -base64 48)" \
  pranobkalitalabs/core-auth-server:latest
```
