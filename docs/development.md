# Local development

## Prerequisites
- JDK 17 (check java -version), Bash or Windows terminal; use the checked-in Maven wrapper.
- Docker running for disposable PostgreSQL integration tests. PostgreSQL 16 for a local development database. Local Mailpit is optional for startup but necessary to exercise email flows without sending real mail.
- Separate frontend configured to the actual local API origin; default backend 8080, frontend origin http://localhost:5173. Ports can be overridden; keep both configs aligned.

## Start isolated dependencies
Example commands use a new disposable local database and a generated local database password. Choose unused host ports; never point development/test at production.
~~~bash
export DB_PASSWORD="$(openssl rand -hex 24)"
docker run --name sprintory-dev-db -d   -e POSTGRES_DB=sprintory_dev -e POSTGRES_USER=sprintory_dev   -e POSTGRES_PASSWORD="$DB_PASSWORD"   -p 127.0.0.1:5432:5432 postgres:16
docker run --name sprintory-dev-mailpit -d   -p 127.0.0.1:1025:1025 -p 127.0.0.1:8025:8025 axllent/mailpit
~~~
Keep these containers for later local sessions or create new names/ports. If reusing an existing DB, manually set its matching username/password/URL; setting new container env does not alter existing users.

## Run
A shell .env file is not automatically read by Spring Boot. The template is intentionally blank and not a runnable environment. Omit optional keys to use defaults; export required values from a protected environment or load a trusted shell-compatible .env with set -a; source .env; set +a. Do not blindly source a file copied from production or one with non-shell syntax. For a fresh isolated dev DB:
~~~bash
export DB_URL=jdbc:postgresql://localhost:5432/sprintory_dev
export DB_USERNAME=sprintory_dev
# DB_PASSWORD must match the local DB created above
export JWT_SECRET="$(openssl rand -hex 32)"
export SPRING_PROFILES_ACTIVE=dev
export COOKIE_SECURE=false
export FRONTEND_URL=http://localhost:5173
export SEED_ADMIN_EMAIL=developer@example.test
export SEED_ADMIN_PASSWORD="$(openssl rand -hex 16)"
export AI_PROVIDER=none
export ATTACHMENTS_STORAGE=local
export SPRINTORY_JIRA_IMPORT_ENABLED=false
export SPRINTORY_JIRA_FORMAT_REPAIR_ENABLED=false

bash ./mvnw spring-boot:run
~~~
DevDataSeeder creates a verified account only if that email does not exist; keep the local seed password available securely. It does not update an existing account's password. The seeded account becomes workspace admin by creating a workspace. The default profile is dev unless overridden; never use dev on a remote/public host. Google dummy credentials allow startup but do not provide real login; Slack/GitHub blank config disables connecting. The model stays off.

Wait for Started SprintoryBackendApplication, then open http://localhost:8080/swagger-ui.html or use curl:
~~~bash
curl -sS -o /dev/null -w 'HTTP %{http_code}\n'   http://localhost:8080/api/v1/auth/me
~~~
A fresh anonymous request returns 401. Log in with local seed credentials through frontend/Swagger, create a workspace/project and exercise authorized endpoints. Mail inbox: http://localhost:8025.

## Commands
~~~bash
bash ./mvnw -B compile
bash ./mvnw -B -Dtest=SomeTest test
bash ./mvnw -B -Dtest=SomeTest#someMethod test
bash ./mvnw -B clean verify
~~~
On Windows use mvnw.cmd equivalents. Full verify needs Docker; CI installs report fonts. See [testing](integration-tests.md).

## Common problems
- JWT_SECRET unresolved / invalid: export nonempty key of sufficient length; the code uses UTF-8 bytes for HMAC.
- Invalid boolean or number: blank env values defeat property defaults.
- Port already used: identify the listener and use an unused backend port via SERVER_PORT; update frontend URL/API proxy. If curl returns an Apache page, that is not Sprintory.
- DB connection or Flyway checksum/schema failure: confirm DB_URL and PostgreSQL are correct, inspect flyway_schema_history. Never repair/drop a shared DB automatically; only recreate an explicitly disposable local database when appropriate.
- Login fails: verify the backend is listening; cookie origin, HttpOnly cookie and credentialed CORS; dev seed email and initial password; registration requires usable SMTP.
- No Swagger in prod: expected; use development profile on an isolated local instance.

Configuration: [template](../.env.example), [property reference](reference/configuration.md), [authentication](auth-endpoints.md), [deployment](deployment.md).
