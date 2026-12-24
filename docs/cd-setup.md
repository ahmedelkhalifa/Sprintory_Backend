# CI/CD: automatic tests and releases

## Overview

Two GitHub workflows take care of testing and releasing:

| Workflow | When it runs | What it does |
| --- | --- | --- |
| [Backend CI](../.github/workflows/ci.yml) | On every pull request to `main` and every push to `main` | Builds the project and runs all tests |
| [Backend CD](../.github/workflows/cd.yml) | After CI has passed for a push to `main`, or when started by hand from `main` | Publishes the image and updates the server |

The release workflow is **off by default**. It starts working when the repository variable `SPRINTORY_CD_ENABLED` is `true`.

## What a release does

```mermaid
flowchart LR
  Merge[Merge to main] --> CI[Tests pass]
  CI --> Build[Build image]
  Build --> Hub[Publish to Docker Hub]
  Hub --> Server[Server pulls image]
  Server --> Run[Database and backend start]
```

1. The image is built from the tested commit and published with two tags: `sha-<commit>` and `latest`.
2. GitHub connects to the server over SSH and runs the [deploy script](../scripts/deploy_backend.sh).
3. The script checks that the required settings exist, pulls exactly the `sha-…` image and starts the database and the backend.
4. When they are running, the image is also marked as `latest` on the server.

Releases run one after another, never at the same time. A release never changes the server's `.env` or `docker-compose.yml`, and never starts the proxy.

A release that is started by hand does not wait for CI. Check first that the tests of that commit have passed.

## Setting it up

### 1. Prepare the server

Follow [deployment](deployment.md) until `~/deploy/docker-compose.yml` and `~/deploy/.env` exist and the backend has started once.

The SSH user must be able to use Docker, either directly or with `sudo` without a password. This gives the user full control of the server, so use an account made only for releases.

### 2. Create an SSH key for releases

```bash
ssh-keygen -t ed25519 -f sprintory_deploy -N ""
ssh-copy-id -i sprintory_deploy.pub <user>@<server>
```

Don't use your personal key.

Then get the server's own key line, which protects against connecting to a wrong server:

```bash
ssh-keyscan -t ed25519 <server> > known_host
ssh-keygen -lf known_host
```

On the server itself, run `ssh-keygen -lf /etc/ssh/ssh_host_ed25519_key.pub`. Use the line only if both fingerprints are the same.

### 3. Configure the repository

On GitHub, open **Settings → Secrets and variables → Actions**.

| Variable | Value |
| --- | --- |
| `DOCKERHUB_IMAGE` | The image name in lower case without a tag, for example `your-name/sprintory-backend` |
| `DOCKERHUB_USERNAME` | The Docker Hub user that may publish it |
| `VPS_HOST` | The server's address |
| `VPS_USER` | The SSH user |
| `SPRINTORY_CD_ENABLED` | `true`, but only as the last step |

| Secret | Value |
| --- | --- |
| `DOCKERHUB_TOKEN` | A Docker Hub access token with permission to publish. Don't use the password. |
| `VPS_SSH_KEY` | The private key from step 2 |
| `VPS_SSH_KNOWN_HOSTS` | The checked line from step 2 |

If the image is private, also run `docker login` on the server for the user that runs Docker. With `sudo`, that is `root`.

### 4. Try it

Set `SPRINTORY_CD_ENABLED` to `true`. Then open **Actions → Backend CD → Run workflow** and choose `main`.

## Checking a release

The workflow only knows that the containers are running, not that the application answers. After a release:

1. Check that the workflow used the commit you expect.
2. Run `docker compose ps` and `docker compose logs --tail=100 backend` on the server.
3. Call `https://api.example.com/api/v1/auth/me`. It should answer 401.
4. Log in and open a project.

There is no automatic way back. See [going back to an older version](deployment.md#going-back-to-an-older-version).

Set `SPRINTORY_CD_ENABLED` to `false` while you restore a backup or move files, so that no release starts in between.

## Common problems

| Message | Solution |
| --- | --- |
| `Missing configuration: …` | The named variable or secret is not set in the repository. |
| `Missing nonempty … in deploy/.env` | Fill in this setting on the server. |
| `Expected …/docker-compose.yml and …/.env` | One of the two files is missing in `~/deploy`. |
| `Cannot reach Docker` | The SSH user may not use Docker. |
| `Host key verification failed` | The server's key does not match `VPS_SSH_KNOWN_HOSTS`. Check the fingerprint again before you change the secret. |

The image is built for `linux/amd64` servers, not for ARM.

**Related guides:** [Deployment](deployment.md) · [Tests](integration-tests.md)
