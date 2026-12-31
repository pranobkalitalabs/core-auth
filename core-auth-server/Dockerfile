# syntax=docker/dockerfile:1.7
#
# Build from the repository root (multi-module build):
#   docker build -f core-auth-server/Dockerfile -t pranobkalitalabs/core-auth-server:local .

# ---------- 1. Build stage: compile with Maven (runs natively, the JAR is platform independent) ----------
FROM --platform=$BUILDPLATFORM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml ./
COPY core-auth-starter ./core-auth-starter
COPY core-auth-server ./core-auth-server
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp -pl core-auth-server -am package -DskipTests

# ---------- 2. Runtime stage: small JRE-only Alpine image, non-root ----------
FROM eclipse-temurin:21-jre-alpine
LABEL org.opencontainers.image.title="core-auth-server" \
      org.opencontainers.image.description="Plug-and-play authentication API (Spring Boot 4, PostgreSQL, JWT)" \
      org.opencontainers.image.licenses="MIT" \
      org.opencontainers.image.source="https://github.com/pranobkalitalabs/core-auth"

RUN addgroup -S coreauth && adduser -S -G coreauth coreauth
WORKDIR /app
COPY --from=build --chown=coreauth:coreauth /workspace/core-auth-server/target/core-auth-server.jar app.jar
USER coreauth

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget -q -O /dev/null http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
