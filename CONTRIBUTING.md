# Contributing to `core-auth`

Contributions, bug reports, and feature ideas are welcome!

## Prerequisites
- **Java 21+** (Eclipse Temurin recommended)
- **Maven 3.9+**
- **Docker** (required for Testcontainers PostgreSQL 16 integration tests)

## Local Development Workflow
1. Fork the repository and create a focused branch (`git checkout -b feat/your-feature`).
2. Keep every auto-configured bean annotated with `@ConditionalOnMissingBean` so host apps can override it cleanly.
3. Add or update unit tests (`*UnitTest.java`) and integration tests (`*IntegrationTest.java`).
4. Run the full test suite before opening a Pull Request:
   ```bash
   mvn test
   ```
5. Update `README.md` / `docs/` if you add or change configuration properties or endpoints.

## Security
Never commit secrets, `.env` files, or private keys. Report security issues responsibly via GitHub Issues or maintainer contact.
