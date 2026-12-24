# Deployment

## Overview

In production, the backend runs on one server with Docker Compose. The server needs only two files: [docker-compose.yml](../deploy/docker-compose.yml) and a `.env` file with the settings. It does not need the source code, because the finished image comes from Docker Hub.

| Container | What it is | Reachable from |
| --- | --- | --- |
| `db` | PostgreSQL 16 | Only the backend |
| `backend` | The Sprintory backend | Only the proxy |
| `nginx` | Nginx Proxy Manager, which handles HTTPS | The internet (ports 80 and 443), and its admin page on port 81 |

The data is kept in Docker volumes, so it survives restarts and updates. The frontend is deployed separately.

This page uses `example.com`. Replace it with your own domain.

## Before the first start

1. **Domain.** Create DNS records for `api.example.com` and `app.example.com` that point to the server. Both must belong to the same domain, otherwise the login cookies are not sent.
2. **Email.** Choose an email provider and note its host, port and login. Without working email, nobody can register.
3. **Google sign-in** (optional). In the Google console, add this redirect address: `https://api.example.com/login/oauth2/code/google`.
4. **Image.** Publish the backend image with the [release workflow](cd-setup.md), or by hand:

   ```bash
   docker build -t your-name/sprintory-backend:latest .
   docker push your-name/sprintory-backend:latest
   ```

## The settings file

On the server, create the folder `~/deploy` and copy `docker-compose.yml` into it. Create `~/deploy/.env`, using [.env.example](../.env.example) as a list of names, and protect it:

```bash
chmod 600 ~/deploy/.env
```

These values are needed:

| Setting | Value |
| --- | --- |
| `BACKEND_IMAGE` | The image, for example `your-name/sprintory-backend:latest` |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | Name, user and a strong password for the database |
| `JWT_SECRET` | A long random text. Create one with `openssl rand -base64 48`. |
| `FRONTEND_URL` | `https://app.example.com` |
| `COOKIE_SECURE` | `true` |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | From your email provider |
| `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS` | Usually both `true` |

Optional features have their own settings:

| Feature | Guide |
| --- | --- |
| Google sign-in | [Authentication](auth-endpoints.md) |
| GitHub | [GitHub and calendar](integrations-docs.md) |
| Slack | [Slack](slack-docs.md) |
| Assistant | [AI assistant](ai-docs.md#setup) |
| Files in Amazon S3 | [File storage and S3](s3-storage-docs.md) |

Good to know:

- **Remove lines you don't use.** An empty value replaces the default and can stop the startup.
- Leave out `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SPRING_PROFILES_ACTIVE` and `ATTACHMENTS_DIR`. The compose file sets them.
- `POSTGRES_USER` and `POSTGRES_PASSWORD` only work when the database is created. To change the password later, change it inside the database first and then in `.env`.
- Never commit this file or share its contents.

## First start

```bash
cd ~/deploy
docker compose pull
docker compose up -d
docker compose logs -f backend
```

The log shows how the database tables are created, and then `Started SprintoryBackendApplication`.

If the server already runs another web server on ports 80 and 443, start only `docker compose up -d db backend` and let that server forward to the backend.

## Set up the proxy

1. Open `http://<server-ip>:81` and set your own admin email and password immediately.
2. Add a proxy host for `api.example.com` that forwards to `http`, host `backend`, port `8080`.
3. Request a certificate for it and turn on **Force SSL**.
4. Turn on **Websockets Support**, which the project chat needs.
5. Add a proxy host for `app.example.com` that forwards to the frontend.
6. Close the admin page to the public. In `docker-compose.yml`, change `"81:81"` to `"127.0.0.1:81:81"` and run `docker compose up -d`. You then reach it through an SSH tunnel: `ssh -L 8181:localhost:81 user@server`, and open `http://localhost:8181`.

The proxy must also:

- accept uploads of at least 101 MB. If uploads fail with an HTML page that says 413, add `client_max_body_size 110m;` to the proxy host's advanced settings.
- wait at least 60 seconds for an answer, because the assistant can take 50 seconds.
- keep its logs private. The address of a calendar feed contains its secret token.

## Check that it works

1. `curl -i https://api.example.com/api/v1/auth/me` answers **401** with a JSON body.
2. Register with a real address, open the link in the email and log in.
3. Attach a photo to a task and download it again.
4. Open the project chat in two browsers and send a message.
5. Run `docker compose restart` and check that everything is still there.

## Updating

With the [release workflow](cd-setup.md), every change on `main` is deployed automatically. By hand:

```bash
cd ~/deploy
docker compose pull backend
docker compose up -d backend
```

Always pull first. Otherwise Docker starts the old image it already has.

- After changing `.env`, run `docker compose up -d backend`. A simple restart does not read the file again.
- If `docker-compose.yml` changed in the repository, copy it to the server yourself. The workflow does not do that.

## Backups

**There are no automatic backups.** Set up a daily job and keep copies on another machine. Two things belong together: the database and the uploaded files. Save the database first.

```bash
cd ~/deploy
docker compose exec -T db sh -c 'pg_dump -Fc -U "$POSTGRES_USER" "$POSTGRES_DB"' > sprintory.dump

docker run --rm -v sprintory-attachments:/data:ro -v "$PWD":/backup alpine \
  tar czf /backup/attachments.tar.gz -C /data .
```

If the files are in S3, back up the bucket instead of the volume. Also keep a safe copy of `.env`, especially `SLACK_ENCRYPTION_KEY`. Without that key, the saved Slack connections can't be used.

### Restoring

Practise this on another machine before you need it. Restoring replaces the current data, so make a new backup first.

```bash
cd ~/deploy
docker compose stop backend

# Replace the database with the one from the backup
docker compose exec -T db sh -c \
  'dropdb -U "$POSTGRES_USER" "$POSTGRES_DB" && createdb -U "$POSTGRES_USER" "$POSTGRES_DB"'
docker compose exec -T db sh -c \
  'pg_restore --exit-on-error -U "$POSTGRES_USER" -d "$POSTGRES_DB"' < sprintory.dump

docker run --rm -v sprintory-attachments:/data -v "$PWD":/backup alpine \
  tar xzf /backup/attachments.tar.gz -C /data
docker compose run --rm --no-deps --user root --entrypoint chown backend \
  -R spring:spring /app/data/attachments

docker compose up -d backend
```

The `chown` command gives the files back to the user that runs the backend.

## Going back to an older version

1. Turn off automatic releases for now by setting `SPRINTORY_CD_ENABLED` to `false`.
2. Set `BACKEND_IMAGE` in `.env` to an older image, for example `your-name/sprintory-backend:sha-<commit>`.
3. Run `docker compose up -d backend`.

An older image does **not** undo database changes. If the newer version changed the database in a way the old one can't use, restore the backup from before the update.

## Common problems

| Problem | Solution |
| --- | --- |
| The backend restarts again and again | Read `docker compose logs backend`. The first error usually names a missing or empty setting. |
| Login works, but the next request answers 401 | The frontend and API are not on the same domain, or `FRONTEND_URL` is wrong. |
| Google says that the redirect address does not match | Compare it with the address in the Google console. It must start with `https`. |
| Uploads fail with "Cannot create the attachment folder" | Run the `chown` command from [Restoring](#restoring). |
| The backend can't connect to the database after a password change | The password in `.env` differs from the one inside the database. |

**Never run `docker compose down -v`.** The `-v` deletes the database, the uploaded files and the certificates.

**Related guides:** [CI/CD](cd-setup.md) · [File storage and S3](s3-storage-docs.md) · [Configuration](reference/configuration.md) · [Architecture](architecture.md)
