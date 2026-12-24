# Local development

This guide takes you from a fresh copy of the repository to a running backend that you can log in to.

## What you need

- **Java 17** (JDK). Check it with `java -version`.
- **Docker**, for the database, the test mailbox and the automated tests.
- A Bash terminal. On Windows, Git Bash works.

You don't need to install Maven, because the repository contains a wrapper (`mvnw`).

## 1. Start the database and mailbox

```bash
export DB_PASSWORD="$(openssl rand -hex 24)"
echo "$DB_PASSWORD"   # keep it, you need it again in a new terminal

docker run --name sprintory-dev-db -d \
  -e POSTGRES_DB=sprintory_dev \
  -e POSTGRES_USER=sprintory_dev \
  -e POSTGRES_PASSWORD="$DB_PASSWORD" \
  -p 127.0.0.1:5432:5432 postgres:16

docker run --name sprintory-dev-mail -d \
  -p 127.0.0.1:1025:1025 -p 127.0.0.1:8025:8025 axllent/mailpit
```

The mailbox (Mailpit) catches every email the backend sends, so nothing reaches real people. Open it at `http://localhost:8025`.

The next time, start the same containers with `docker start sprintory-dev-db sprintory-dev-mail`.

## 2. Set the configuration

The backend reads its settings from environment variables. Run this in the same terminal:

```bash
export DB_URL=jdbc:postgresql://localhost:5432/sprintory_dev
export DB_USERNAME=sprintory_dev
export JWT_SECRET="$(openssl rand -hex 32)"
export FRONTEND_URL=http://localhost:5173
export SEED_ADMIN_EMAIL=developer@example.test
export SEED_ADMIN_PASSWORD="$(openssl rand -hex 16)"
echo "$SEED_ADMIN_PASSWORD"   # the password of your first account
```

| Variable | What it is for |
| --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | The database connection |
| `JWT_SECRET` | Signs the login tokens. At least 32 characters. |
| `FRONTEND_URL` | The only browser address that may call the API |
| `SEED_ADMIN_EMAIL`, `SEED_ADMIN_PASSWORD` | The first account, created at startup if it does not exist |

Everything else has a default for local work: the development profile, the mailbox above, files in `./data/attachments`, and no Google, GitHub, Slack or AI model. The [configuration reference](reference/configuration.md) lists every setting.

**About `.env` files:** the backend does not read a `.env` file by itself. [.env.example](../.env.example) is a list of the names. If you fill in your own `.env`, your IDE can load it (in IntelliJ with the EnvFile plugin), or Bash can:

```bash
set -a; source .env; set +a
```

Give every variable in the file a value or remove its line. An empty value replaces the default and can stop the startup.

## 3. Run the backend

```bash
bash ./mvnw spring-boot:run
```

On Windows without Bash, use `mvnw.cmd spring-boot:run`. Flyway creates all tables on the first start. When you see `Started SprintoryBackendApplication`, check that it answers:

```bash
curl -i http://localhost:8080/api/v1/auth/me
```

**401 is the right answer** here, because you are not logged in yet.

## 4. Try it

1. Open `http://localhost:8080/swagger-ui.html`.
2. Log in with the seed email and password, using the login endpoint.
3. Create a workspace. You become its admin.
4. Create a project in it and try the other endpoints.

To use the frontend, start it separately at the address in `FRONTEND_URL`.

## Useful commands

| Command | What it does |
| --- | --- |
| `bash ./mvnw -B compile` | Compile |
| `bash ./mvnw -B test` | Run the tests |
| `bash ./mvnw -B -Dtest=SomeTest test` | Run one test class |
| `bash ./mvnw -B -Dtest=SomeTest#someMethod test` | Run one test method |
| `bash ./mvnw -B clean verify` | The full build, as in CI |

Tests need Docker, see [tests](integration-tests.md).

## Common problems

| Problem | Solution |
| --- | --- |
| `Could not resolve placeholder 'JWT_SECRET'` or another name | The variable is not set in this terminal. |
| A value can't be converted to a boolean or number | The variable is set but empty. Give it a value or remove it. |
| `JAVA_HOME is not defined correctly` | Set `JAVA_HOME` to the folder of your JDK 17. |
| The port is already in use | Set `SERVER_PORT` to another port and update the frontend's API address. |
| Flyway refuses the database | The database was not created by these migrations, or a migration file was edited. For a local database without important data, remove the container and start again from step 1. |
| Registration answers 503 | The mailbox is not running, so the confirmation email can't be sent. |
| The seed password does not work | The account already existed. Changing the variable does not change its password. |
| Login works, but the next request answers 401 | The frontend does not send cookies, or its address differs from `FRONTEND_URL`. |
| Swagger is not found | The production profile is active. Use `dev`. |

Use the development profile only on your own computer, never on a public server.

**Related guides:** [Architecture](architecture.md) · [API conventions](api-conventions.md) · [Tests](integration-tests.md) · [Deployment](deployment.md)
