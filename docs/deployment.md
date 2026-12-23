# Production deployment and recovery

## Components
The provided [compose](../deploy/docker-compose.yml) runs PostgreSQL 16, the backend Docker Hub image and optional Nginx Proxy Manager. Backend and DB share the sprintory network; DB is internal, persistent db-data volume. Backend has /app/data/attachments mounted on sprintory-attachments, including local working files in S3 mode. Dockerfile builds on JDK 17/Maven, packages skipping tests (CI verifies before publish), runs as non-root spring user on port 8080 with fonts for chart/PDF rendering. Frontend deployment is separate. NPM maps TCP 80/443/81; use one proxy architecture, never start two listeners on the same host ports. Restrict admin UI access and configure certificates, websocket and SSE support; no specific production hostname or topology is assumed.

## Provision and configuration
Make a protected ~/deploy directory, copy compose and create .env from the template only if not already present. Do not overwrite or print real secrets. Set the required POSTGRES_DB, POSTGRES_USER, POSTGRES_PASSWORD, BACKEND_IMAGE, stable strong JWT_SECRET and exact HTTPS FRONTEND_URL, COOKIE_SECURE=true. Compose forces prod profile, DB URL/user/password and local attachment path. Set mail provider host/port/auth/TLS/from, OAuth client credentials and frontend redirect paths if used, integration secrets and S3 config if enabled, AI_PROVIDER/key/model/reasoning setting and budgets if enabled. Keep import/repair flags off. Remove unused empty optional variables when they have nonempty defaults. Protect .env with mode 0600. Prod disables Swagger; forward headers strategy framework is needed for HTTPS redirect URLs. Use same-site app/api domains for SameSite=Lax cookies. Configure proxy max body >=101 MB for upload, compatible websocket upgrade and SSE buffering/timeout settings. The repo does not contain a complete production Nginx configuration.

## Controlled deploy
Normal CD is documented in [CD setup](cd-setup.md). For an authorized manual deployment:
~~~bash
cd ~/deploy
# Use sudo for docker if your host requires it.
docker compose --env-file .env config --quiet
docker compose pull db backend
docker compose up -d --no-build --wait db backend
docker compose ps
docker compose logs --tail=100 backend
~~~
This does not start/reconfigure the proxy. The compose backend has no HTTP healthcheck: wait for Spring application startup and verify real API response through the configured HTTPS host (anonymous GET /api/v1/auth/me should return 401, then test login with an authorized account). Verify Flyway versions, static file access and critical integrations as appropriate. Redact logs, never share environment output or real tokens. If adding a config var to deployment .env, recreate backend (restart alone does not read updated environment).

## Backups and rollback
Before migration/deployment, coordinate a backup of PostgreSQL and the authoritative attachment storage (local volume or S3), plus securely managed configuration/keys as needed. Quiesce writes when required to achieve a consistent DB/file snapshot; never delete active volumes. Use pg_dump/pg_restore and independently backed up files with appropriate access; restore-test in an isolated environment. No automatic backup scheduler is supplied in this repository. Establish retention separately with the operator; S3 durability is not a DB backup.

For rollback choose a known immutable sha-... image and verify compatibility with the current schema. A Flyway migration already applied cannot be undone by changing an image tag; if necessary restore the coordinated backup under an authorized maintenance window. Never edit checksums or run down -v. Confirm Docker Hub permissions and image digest; local :latest can be stale if CD was bypassed. Use the exact deploy tag override inside sudo where needed. Keep production credentials off developer machines and avoid running integration tests against production.
