# Sprintory Backend

Spring Boot REST and live collaboration backend for Sprintory, a Scrum/Kanban project management platform. Java 17, Maven, PostgreSQL 16 and Flyway. The frontend is maintained in a separate repository.

## Developer resources
- **[Documentation index](docs/README.md)** — feature contracts, architecture, access, source-derived API/DTOs and real-time interfaces.
- [Local development](docs/development.md) — prerequisites, environment variables, database and startup.
- [Tests and verification](docs/integration-tests.md) — Maven and Testcontainers.
- [Production deployment](docs/deployment.md) — configuration, CI/CD and recovery.

Start with local setup; Swagger is at /swagger-ui.html when enabled in development. Run bash ./mvnw -B clean verify before submitting a backend PR (Docker needed for integration tests). Do not use production credentials or modify merged Flyway migrations. Current legacy documentation is retained under [docs/archive/](docs/archive/README.md).
