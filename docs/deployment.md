# Deployment

How the backend runs in production: one VPS, Docker Compose, and Nginx Proxy Manager in front.
The frontend is a separate repository with its own container; this file only covers what it needs
from the backend side.

## Overview

| Piece | What it is | Reachable from |
|---|---|---|
| `db` | `postgres:16`, data in the `db-data` volume | backend only |
| `backend` | the image built from this repo's `Dockerfile`, pulled from Docker Hub; local files/temporary uploads in the `sprintory-attachments` volume; optional S3 for permanent files | the proxy only |
| `nginx` | `jc21/nginx-proxy-manager`, configured in its web UI | the internet (80, 443) and the admin UI (81) |

All three share the Docker network `sprintory`. The VPS needs only two files:
`deploy/docker-compose.yml` and a `deploy/.env` next to it. It never needs the source code.

**Why two subdomains of one domain:** the auth cookies are `SameSite=Lax` and CSRF is off (see
`docs/auth-endpoints.md`). The browser sends `Lax` cookies only between pages of the **same site**,
so the frontend and the API must be `app.<domain>` and `api.<domain>`. On two unrelated domains
login looks broken. Do not switch the cookies to `SameSite=None` to work around it.

## 1. Before the first deploy

1. **DNS**: create A records for `api.<domain>` and `app.<domain>`, both pointing at the VPS IP.
2. **Google Console** (OAuth client): add the authorized redirect URI
   `https://api.<domain>/login/oauth2/code/google`. The frontend's "Sign in with Google" button
   links to `https://api.<domain>/oauth2/authorization/google`.
3. **SMTP**: Mailpit is local only. Pick a real provider and note its host, port and credentials.
   Example for Gmail (needs an app password, not the account password): `MAIL_HOST=smtp.gmail.com`,
   `MAIL_PORT=587`, `MAIL_SMTP_AUTH=true`, `MAIL_SMTP_STARTTLS=true`. `MAIL_FROM` must be an address
   the provider lets you send from. Without working SMTP, registration answers 503.
4. **JWT secret**: `JwtService` uses the raw bytes of `JWT_SECRET` and needs at least 32 bytes.
   Generate one with `openssl rand -base64 48`. Never reuse the test or dev secret.
5. **The image**: until the CD workflow exists, build and push it by hand from the repo root:
   ```bash
   docker build -t <dockerhub-user>/sprintory-backend:latest .
   docker push <dockerhub-user>/sprintory-backend:latest
   ```

## 2. `deploy/.env` on the VPS

Start from `.env.example`. Give every key a value: an empty one defeats its default and can stop
startup.

- **Leave out** `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SPRING_PROFILES_ACTIVE` and
  `ATTACHMENTS_DIR`. The compose file sets them (`prod` profile, `db` as host, credentials from the
  `POSTGRES_*` keys, attachment working directory in the volume) and would override them anyway.
- **Set** `BACKEND_IMAGE`, `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`.
- **Production values**: `COOKIE_SECURE=true`, `FRONTEND_URL=https://app.<domain>`, the real
  `MAIL_*` values, the real `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET`, the new `JWT_SECRET`.
- **GitHub (R28):** `GITHUB_APP_SLUG`, `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET`,
  `GITHUB_WEBHOOK_SECRET` of the **production** GitHub App, whose webhook URL is
  `https://api.<domain>/api/v1/integrations/github/webhook` and whose callback URL is
  `https://app.<domain>/integrations/github/callback`. Setup steps: [integrations-docs.md §9](./integrations-docs.md#9-github-app-setup-and-configuration).
- **Slack (R28):** set `SLACK_CLIENT_ID`, `SLACK_CLIENT_SECRET` and `SLACK_ENCRYPTION_KEY`
  in `deploy/.env`. Generate the key with `openssl rand -base64 32` (32 random bytes,
  Base64-encoded); keep it stable across redeployments and back it up securely. The Slack app
  requires bot scopes `incoming-webhook` and `files:write`, with public distribution enabled.
  Register the exact HTTPS frontend redirect `https://app.<domain>/integrations/slack/callback`
  in the app settings; local testing requires an HTTPS tunnel and matching `FRONTEND_URL`.
  Empty Slack variables disable new connections without preventing startup. Never commit secrets.
  See [slack-docs.md](./slack-docs.md) for reauthorization and channel access.
- **AI Assistant (R32–R37):** `AI_PROVIDER=openai`, the production `AI_API_KEY` and
  `AI_MODEL=gpt-6-luna` (`AI_REASONING_EFFORT` stays at its default `none`, which this model needs
  for our tools); optionally `AI_SERVER_MONTHLY_TOKENS` and `AI_WORKSPACE_MONTHLY_TOKENS` (defaults
  5,000,000 and 1,000,000). Without them the assistant answers 503 and everything else works;
  rule-based insights never need them. Also set a monthly spending limit in the provider's
  dashboard. Keep Nginx Proxy Manager's proxy read timeout at its default 60 s or higher: an answer
  may take up to 50 s. Details: [ai-docs.md §11.2](./ai-docs.md#112-configuration-environment-variables-only).
- `SEED_ADMIN_*` are not needed: the seeder runs only under the `dev` profile.

`POSTGRES_USER` and `POSTGRES_PASSWORD` take effect **only the first time** the `db-data` volume is
created. Changing them later does not change the existing database, and the backend then fails to
connect. To change the password, run `ALTER USER` inside the database, then update `.env`.

`deploy/.env` is gitignored. Do not commit it.

## 3. First start

In the folder with `docker-compose.yml` and `.env`:

```bash
docker compose pull
docker compose up -d
docker compose logs -f backend
```

The backend log should show Flyway applying the migrations from `db/migration` and then the
application starting. Prod runs `ddl-auto=validate`, so a missing migration stops startup here.

## 4. Nginx Proxy Manager (in the browser)

1. Open `http://<vps-ip>:81` and set your own admin email and password straight away.
2. **Proxy host `api.<domain>`**: scheme `http`, forward hostname `backend`, port `8080`. On the SSL
   tab request a Let's Encrypt certificate and turn on **Force SSL**.
3. **Proxy host `app.<domain>`**: forward to the frontend container (its name and port on the
   `sprintory` network), with a certificate and Force SSL as above.
4. **Upload size** (attachments, R25): an upload can be up to 5 × 20 MB, so the proxy must accept
   request bodies of about 101 MB. Nginx Proxy Manager's own configuration allows large bodies,
   but if an upload of a few MB fails with an **HTML** "413 Request Entity Too Large" page (the
   backend's own 413 is JSON with `FILE_TOO_LARGE`), add `client_max_body_size 110m;` on the
   `api.<domain>` proxy host's **Advanced** tab.
5. The proxy sends `X-Forwarded-Proto` by default. `application-prod.properties` sets
   `server.forward-headers-strategy=framework` so Spring trusts it. Without it, the Google
   `redirect_uri` would start with `http://` and Google would reject it.
6. **Calendar feed URLs (R28)** carry their secret token in the path
   (`/api/v1/ical/<token>.ics`), so the proxy's access logs contain those tokens. Treat the logs
   as confidential, and do not share them. GitHub must be able to reach
   `https://api.<domain>/api/v1/integrations/github/webhook`; no extra proxy setting is needed.
7. Close the admin UI to the public afterwards. Docker-published ports bypass `ufw`, so a firewall
   rule alone does not do it. Change the mapping in `docker-compose.yml` to `"127.0.0.1:81:81"`,
   run `docker compose up -d`, and reach the UI through an SSH tunnel:
   `ssh -L 8181:localhost:81 <user>@<vps-ip>`, then open `http://localhost:8181`.

## 5. Check that it works

1. `curl https://api.<domain>/api/v1/auth/me` returns the 401 JSON body.
2. Register with a real address, receive the email, follow the link, log in from
   `https://app.<domain>`. In the browser dev tools the `access_token` and `refresh_token` cookies
   are set on `api.<domain>` and sent on later API calls.
3. Sign in with Google.
4. Attach a PDF and a photo to a task, download both, and check that the photo comes back as
   `.webp`. A failed upload with `AccessDeniedException` or "Cannot create the attachment folder"
   in the backend log means the volume is not writable (see §6, attachments).
5. `docker compose restart` and check that the data, attachments included, is still there.

## 6. Day to day

- **Update**: merging to `main` deploys through CD (`docs/cd-setup.md`), which also keeps the VPS's
  local `latest` tag equal to the deployed image. CD never uploads `docker-compose.yml`: when that
  file changes (as it did for attachments), copy it to the VPS by hand first (the `scp` in
  `docs/cd-setup.md`). By hand, always pull first:
  `docker compose pull backend && docker compose up -d backend`. Compose never re-pulls a tag it
  already has, so `up -d` alone reuses whatever `latest` was cached, which can be an old image.
- **Roll back**: set `BACKEND_IMAGE` to an earlier tag in `.env`, then `docker compose up -d`.
  This only works if images are pushed with a tag per version, not only `latest`. A rolled-back
  image cannot undo migrations a newer one already applied.
- **Logs**: `docker compose logs -f backend` (or `db`, `nginx`).
- **Backup**: `docker compose exec -T db pg_dump -U <POSTGRES_USER> <POSTGRES_DB> > backup.sql`.
  Restore into an empty database with
  `docker compose exec -T db psql -U <POSTGRES_USER> <POSTGRES_DB> < backup.sql`.
- **Attachments backup (local provider)**: the files are in the `sprintory-attachments` volume, not in the database,
  so back them up **together with** the dump (dump first, then the files):
  ```bash
  docker run --rm -v sprintory-attachments:/data -v "$PWD":/backup alpine \
    tar czf /backup/attachments.tar.gz -C /data .
  ```
  Restore (backend stopped), then give the files back to the container's `spring` user:
  ```bash
  docker run --rm -v sprintory-attachments:/data -v "$PWD":/backup alpine \
    tar xzf /backup/attachments.tar.gz -C /data
  docker compose run --rm --no-deps --user root --entrypoint chown backend -R spring:spring /app/data/attachments
  ```
  A database row whose file is missing answers downloads with a 500; extra files without a row are
  removed by the nightly clean-up after a day.
- **S3 storage (PMP-166)**: the default remains local. The existing Compose `env_file: .env` forwards `ATTACHMENTS_STORAGE`, `ATTACHMENTS_S3_BUCKET`, `AWS_REGION` and SDK credentials; no Compose change is required. In S3 mode the volume remains mounted for temporary uploads, but the authoritative permanent files are in the bucket. Back up the S3 objects together with the database; a DB dump or local volume backup alone is not sufficient. Follow [S3 storage setup, migration and rollback](./s3-storage-docs.md) before changing providers. Never enable S3 against an empty bucket while the database references local attachments.
- **Attachments volume**: the image creates `/app/data/attachments` owned by its `spring` user, and
  Docker copies that owner into the volume when it is first created. Nothing has to be done on the
  VPS. Only if the volume was created by hand (or by an older image) and uploads fail, run the
  `chown` command above once.
- **Memory**: the backend runs with `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=60` (in the compose
  file), because converting a large photo to WebP needs about 200 MB of heap. On a VPS with little
  RAM next to Postgres, lower `app.attachments.images.max-concurrent` rather than the percentage.
- **Never** run `docker compose down -v`: `-v` deletes the volumes, which means the database, the
  attachment files and the proxy's certificates.

## 7. What the frontend needs

- API base URL `https://api.<domain>`; CORS allows exactly `FRONTEND_URL`.
- Every request with `credentials: 'include'` (fetch) or `withCredentials: true` (axios), or the
  cookies are not sent.
- Its container joins the existing network in its own compose file:
  ```yaml
  networks:
    sprintory:
      external: true
  ```
- Its routes must match the emailed-link paths (`VERIFY_EMAIL_PATH`, `RESET_PASSWORD_PATH`,
  `INVITE_PATH`) and the Google redirect paths (`OAUTH2_SUCCESS_PATH`, `OAUTH2_FAILURE_PATH`).