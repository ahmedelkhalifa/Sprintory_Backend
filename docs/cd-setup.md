# Continuous integration and delivery

## Workflow
[Backend CI](../.github/workflows/ci.yml) runs on PR/main pushes and manual dispatch, Java 17/Ubuntu, Maven verify with PostgreSQL Testcontainers and fonts. [Backend CD](../.github/workflows/cd.yml) is gated by repository variable SPRINTORY_CD_ENABLED=true. It runs after a successful CI push to main or manual dispatch from main; explicit dispatch is not itself proof of a just-completed CI run. It checks out the selected SHA, publishes linux/amd64 Docker Hub tags sha-<SHA> and latest, and SSHes into the VPS with host verification. Deployments serialize per production concurrency group. The [SSH deploy script](../scripts/deploy_backend.sh) checks config, overrides BACKEND_IMAGE with exact SHA (inside sudo if needed), pulls and runs db/backend, then tags the successfully running local image latest. It never uploads/replaces .env or starts the proxy. Compose --wait is not an HTTP readiness check.

## Repository settings
| Variable | Meaning |
| --- | --- |
| SPRINTORY_CD_ENABLED | true only when configured and authorized |
| DOCKERHUB_IMAGE | lowercase namespace/repository without tag |
| DOCKERHUB_USERNAME | approved push user |
| VPS_HOST | verified host/DNS |
| VPS_USER | dedicated deploy account |

Secrets: DOCKERHUB_TOKEN (limited registry access), VPS_SSH_KEY (dedicated key), VPS_SSH_KNOWN_HOSTS (verify fingerprint with trusted server access before storing). Private images also require pull access from the VPS Docker account. Docker group/passwordless sudo access is root-equivalent; restrict it. Install compose and prepare ~/deploy/.env on the VPS before enabling CD. Production details stay in secrets/configuration, not this repo.

## Deployment verification
Check the workflow run corresponds to the intended SHA and CI result; confirm the image ID/tag and backend startup logs, authenticated smoke checks and Flyway versions. No automatic application HTTP probe or rollback is supplied. Disable CD during coordinated backup, restore or migration windows. Use [deployment runbook](deployment.md) for rollback requirements. Never revert an image blindly across an incompatible DB schema.
