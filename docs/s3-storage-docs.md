# Sprintory — AWS S3 attachment storage (PMP-166 / SPR-34)

**Scope:** task and subtask attachments. Regular Amazon S3, not Lightsail Object Storage. Existing attachment API, permission checks, validation, compression, metadata and retention stay unchanged. No database migration or frontend change. Generated handover ZIPs and report files are separate features; handover can read attachment contents through `AttachmentStorage.load`.

## 1. Configuration and behaviour

| Environment variable | Default / required | Meaning |
| --- | --- | --- |
| `ATTACHMENTS_STORAGE` | `local` | `local` or `s3`; any other value fails normal app startup (no storage bean) |
| `ATTACHMENTS_DIR` | `./data/attachments` locally; set by Compose in production | Writable local directory; required for `.tmp` even with S3 |
| `ATTACHMENTS_S3_BUCKET` | Required in S3 mode | Dedicated private general-purpose S3 bucket |
| `AWS_REGION` | Required in S3 mode | Actual bucket region code, e.g. `eu-central-1`; do not assume it from a country name |
| SDK credentials | Default credentials provider chain | Configure outside the repository; see §3 |

`LocalAttachmentStorage` keeps files at `ab/cd/<uuid>`. `S3AttachmentStorage` uses `attachments/ab/cd/<uuid>`, with `ab` and `cd` taken from the first four characters of the **existing** lowercase UUID. File names never become object keys. For example `3fa2b6c1-0d4e-4f7a-9b8c-1d2e3f4a5b6c` maps to `attachments/3f/a2/3fa2b6c1-0d4e-4f7a-9b8c-1d2e3f4a5b6c`.

- Only one provider is active. No fallback, dual writes or startup migration. Local mode does not construct an S3 client or contact AWS. S3 mode validates nonempty configuration at startup; bucket access must be verified operationally before enabling it.
- Uploads go through the existing API. The service validates all files and compresses images locally, then writes each final file through a file-backed SDK request (SSE-S3, conditional PUT to prevent overwrites). PostgreSQL metadata is saved in the existing transaction. A successful upload removes the temporary file.
- Downloads and previews still check permissions before touching storage. `HEAD` detects a missing object before constructing the response; `GET` opens a stream when Spring reads the resource. The caller must close the stream. No public/presigned URL, no browser AWS credentials, no S3 CORS configuration. Existing API headers and file names are preserved. A failure during an already-started download may interrupt the response; it cannot always be converted into a JSON error.
- The SDK uses bounded API-call/attempt timeouts and normal SDK retry policy. On storage failure the existing generic server-error response is used; logs from the adapter contain only operation and HTTP status or SDK exception class. Never enable SDK wire/credential debug logging in production.
- Confirmed transaction rollback attempts deletion of every known stored object, even if an earlier deletion fails. An ambiguous transaction outcome is not treated as a confirmed rollback. Lost acknowledgements, failed rollback deletes and crashed uploads are handled by existing orphan cleanup.
- Soft deletion is unchanged. At 04:10 the existing job removes rows deleted more than 30 days ago, then unreferenced objects older than one day, and stale local temp files. Inventory uses paginated S3 listing, accepts only the exact UUID layout, and aborts on a list failure. Missing object deletion is harmless. No date-based bucket expiration for live attachments. A failed cleanup is retried at the next scheduled run; operators should investigate repeated failures.
- S3 is not a substitute for backups. The database and authoritative files must be backed up together. Plan for independent recovery of the bucket. Do not mix other databases, installations, test files or generated exports in this bucket.

## 2. Region and cost

The existing host is an Amazon Lightsail VPS. The current AWS Lightsail region list does **not** contain Belgium. Confirm the actual region in Lightsail console → Instances → the instance's location, or from the VPS (read-only IMDSv2 query):

```bash
TOKEN=$(curl --noproxy '*' -fsS --connect-timeout 2 --max-time 5 -X PUT \
  http://169.254.169.254/latest/api/token \
  -H 'X-aws-ec2-metadata-token-ttl-seconds: 60') && \
curl --noproxy '*' -fsS --connect-timeout 2 --max-time 5 \
  -H "X-aws-ec2-metadata-token: $TOKEN" \
  http://169.254.169.254/latest/meta-data/placement/region && printf '\n'
unset TOKEN
```

If IMDS is unavailable, use the console; do not enable or change IMDS for this check. Create S3 in that confirmed region where possible. AWS credits are available according to the team; verify applicability, balance and expiry in Billing. Previous 5 GB/12-month Free Tier is not a permanent allowance. Storage, PUT/LIST, GET/HEAD, and applicable transfer are billed; storage is cumulative. Normal download uses one HEAD and one GET; delete uses one HEAD and one DELETE; the nightly inventory costs LIST requests. The earlier Frankfurt pricing estimate is a reference only, not a confirmed deployment-region quote. Configure a monthly budget alert (e.g. $5 for S3 initially) and review actual usage. A budget alert is not a hard cap. Do not automatically delete files or disable storage when the budget is reached.

## 3. AWS setup (Ahmed, account owner)

Do **not** share the AWS root account password or broad administrator credentials. Ahmed can carry out these steps himself. No AWS console access is necessary for backend development. For implementation verification, a limited authorized operator can use a separate temporary identity/session against the empty new bucket. For production on Lightsail, ordinary EC2 instance profile instructions do not apply. Temporary workload credentials are preferred where practical; if there is no existing suitable mechanism, a dedicated restricted IAM user with a rotated access key is a reasonable small-project fallback. IAM Roles Anywhere is an option if the team has suitable certificate infrastructure; do not build it solely for this migration without agreement.

1. In Amazon S3 (not the Lightsail object storage screen), create a **general purpose bucket** in the confirmed region. Choose a globally unique name, e.g. `sprintory-prod-attachments-<unique-suffix>`. Do not use this example literally. Send the actual bucket name and region to the developer (not secrets).
2. Leave all four **Block Public Access** settings on; Object Ownership = **Bucket owner enforced** (ACLs disabled). Use default encryption **SSE-S3** (Amazon S3 managed keys). No website hosting, public policy, CORS or public links. S3 Standard is the default storage class.
3. For the existing physical deletion/retention semantics, leave versioning disabled initially. If the team later chooses versioning for recovery, agree noncurrent-version retention and lifecycle settings first: deleting a current version alone does not remove historical bytes and incurs costs. Do not create a lifecycle rule that expires live attachments based solely on age. Maintain independent backups with separately authorized credentials.
4. Create a dedicated IAM workload identity (temporary credentials preferred, restricted access key only if necessary). Attach this identity policy, replacing **both** occurrences of `REPLACE_WITH_BUCKET` with the exact bucket name. The bucket is dedicated, so listing the bucket is allowed; object operations are restricted to `attachments/`. Bucket-level listing is also needed to distinguish a missing object (404) from denied access (403). There is no account-wide S3 or IAM access.

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "ListDedicatedBucket",
      "Effect": "Allow",
      "Action": ["s3:ListBucket", "s3:GetBucketLocation"],
      "Resource": "arn:aws:s3:::REPLACE_WITH_BUCKET"
    },
    {
      "Sid": "AttachmentObjectsOnly",
      "Effect": "Allow",
      "Action": ["s3:GetObject", "s3:PutObject", "s3:DeleteObject"],
      "Resource": "arn:aws:s3:::REPLACE_WITH_BUCKET/attachments/*"
    }
  ]
}
```

5. In the bucket Permissions → Bucket policy, add an HTTPS-only deny (merge into any existing policy rather than replacing unrelated policy statements). Replace both bucket placeholders. This grants no public access.

```json
{
  "Version": "2012-10-17",
  "Statement": [{
    "Sid": "RequireTls",
    "Effect": "Deny",
    "Principal": "*",
    "Action": "s3:*",
    "Resource": ["arn:aws:s3:::REPLACE_WITH_BUCKET", "arn:aws:s3:::REPLACE_WITH_BUCKET/*"],
    "Condition": {"Bool": {"aws:SecureTransport": "false"}}
  }]
}
```

6. Set a billing alert and confirm applicable credits. If using a long-lived access key, provision it through a secure server session/approved secret mechanism, not chat, email, a terminal transcript, Git, screenshots or a public file. Give only the backend workload access; restrict SSH and Docker access on the server (Docker administrators can inspect container environments). Rotate/revoke keys if exposed. Temporary credentials require a refresh mechanism for continuous production use.

The existing `~/deploy/.env` is loaded via the Compose `env_file` and already holds application secrets. Restrict its permissions to the server operator (`chmod 600 ~/deploy/.env`). In a protected editor, configure `AWS_REGION`, `ATTACHMENTS_S3_BUCKET`, and, for the access-key fallback, `AWS_ACCESS_KEY_ID` and `AWS_SECRET_ACCESS_KEY`. Include `AWS_SESSION_TOKEN` only for a temporary session and arrange renewal; remove stale tokens for static credentials. Do not print the file or `docker inspect` environment in shared logs. Keep `ATTACHMENTS_STORAGE=local` until the migration is verified. For the runtime SDK, use standard AWS endpoints and HTTPS; do not set endpoint override environment variables in production.

## 4. Development and verification

Default local and CI tests use local storage and no AWS credentials. Run from the backend repository with Docker running:

```bash
bash mvnw clean verify -Dsprintory.s3.integration=true
PYTHONDONTWRITEBYTECODE=1 python3 -m unittest discover -s scripts -p 'test_attachments_s3_migrate.py' -v
```

The first command includes a disposable PostgreSQL fixture and an opt-in S3 HTTP round-trip against LocalStack Community `4.12.0`, started by Testcontainers. Fake credentials and an explicit emulator endpoint are set inside the test only; no AWS account needed. The SDK adapter unit tests check encryption, key validation, streaming, missing vs denied objects, pagination, cleanup, and failure handling. The existing attachment HTTP tests cover existing API, permissions, file rules and local-provider regression. The migration tests use an in-memory fake AWS store to check resume, verification, conflicts, rollback and dry-run behaviour.

After Ahmed creates the empty bucket, run the actual AWS provider smoke test with credentials available only in an authorized environment and no existing attachment objects. It writes one generated object and deletes it. A failure must be resolved before cutover. This is separate from the local test suite; do not enable it in normal CI.

```bash
# Set actual AWS_REGION and SPRINTORY_S3_TEST_BUCKET, and arrange scoped credentials securely.
bash mvnw -Dtest=S3AttachmentStorageAwsSmokeTest -Dsprintory.s3.awsSmoke=true test
```

The real AWS test verifies SDK upload/download/delete, not a full HTTP application deployment. Check the bucket's public access configuration separately. If smoke test fails after a write, inspect the test object and resolve it before migration. Never run this test against an already populated attachment bucket.

## 5. Production activation — runbook

**Do not run automatically during startup or CI/CD.** Merging the code can deploy it with local storage unchanged. Only activate after local verification, PR review, empty-bucket real SDK smoke test, AWS authorization and a scheduled maintenance window. No Compose or DB schema changes are required. The exact commands should be reviewed against the current deployment at the time of cutover. Freeze CD and any other backend process for the entire transfer/verification window; stop the backend (not PostgreSQL). This prevents concurrent uploads, deletes and cleanup. An empty bucket must not be activated while metadata references old local files.

### 5.1 Snapshot and inventory

With backend stopped, take a fresh DB backup, local volume archive and manifest. Commands below assume the current `~/deploy` stack (`backend`, `db`, `sprintory-attachments` volume), access to Docker, and operator-only backup directory. Use `sudo docker` if required. Do not remove the old volume.

```bash
set -euo pipefail
umask 077
cd ~/deploy
BACKUP="$HOME/backups/s3-cutover-$(date +%Y%m%d_%H%M%S)"
mkdir -p "$BACKUP/local"
docker compose stop backend
# The DB remains running. Record exactly every referenced attachment, including soft-deleted rows.
docker compose exec -T db sh -c 'pg_dump -Fc -U "$POSTGRES_USER" "$POSTGRES_DB"' > "$BACKUP/before.dump"
docker compose exec -T db sh -c 'pg_restore -l' < "$BACKUP/before.dump" > "$BACKUP/before.dump.toc"
docker compose exec -T db sh -c 'psql -X -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "COPY (SELECT storage_key, size_bytes FROM task_attachments ORDER BY storage_key) TO STDOUT WITH CSV HEADER"' > "$BACKUP/manifest.csv"
docker run --rm -v sprintory-attachments:/data:ro alpine tar -czf - -C /data . > "$BACKUP/attachments.tar.gz"
sha256sum "$BACKUP/before.dump" "$BACKUP/attachments.tar.gz" > "$BACKUP/sha256sums.txt"
sha256sum -c "$BACKUP/sha256sums.txt"
tar -xzf "$BACKUP/attachments.tar.gz" -C "$BACKUP/local"
printf 'Backup location: %s\n' "$BACKUP"
```

Confirm backup files, PostgreSQL archive contents, manifest count and local source before proceeding. Preserve the backup in protected storage; checksum plus TOC verification is not a full restore rehearsal. For a transfer on another authorized machine, securely copy the snapshot and manifest there, keep all permissions restrictive, and securely remove temporary working copies according to the team's backup policy.

### 5.2 Transfer and verify

Use `scripts/attachments_s3_migrate.py` from this repository, with Python 3 and a current **AWS CLI v2** supporting `put-object --if-none-match` and `get-object --checksum-mode`. The CLI must be authenticated securely in the operator's environment (separate from Compose; do not assume `env_file` exports variables to the shell). No administrator access needed. Verify the AWS identity and actual bucket/region privately; never print credentials. The script uses standard AWS endpoints and auto-paginates inventory. It refuses to overwrite objects or existing local files, and does not modify the database or delete anything. It validates local sizes against the complete manifest before writes, verifies existing destination objects first, copies missing referenced objects and downloads each for SHA-256 comparison. Do not use a raw recursive `aws s3 sync --delete`.

```bash
# Run in a shell with the actual BACKUP, BUCKET and REGION variables set.
# Specify the actual absolute script path on the authorized machine.
python3 /path/to/attachments_s3_migrate.py \
  --manifest "$BACKUP/manifest.csv" --local-dir "$BACKUP/local" \
  --bucket "$BUCKET" --region "$REGION" --direction to-s3
# Repeat with --apply only after reviewing the inventory.
python3 /path/to/attachments_s3_migrate.py \
  --manifest "$BACKUP/manifest.csv" --local-dir "$BACKUP/local" \
  --bucket "$BUCKET" --region "$REGION" --direction to-s3 --apply
```

Without `--apply` this is an inventory/size check only, not byte-level verification. With `--apply`, all referenced files must print `Verified` and the final SUCCESS count must equal the manifest count. An error stops the operation; leave local storage active, investigate, and rerun. Already matching destination files are not uploaded again. Orphans and `.tmp` files are not migrated. Same-region transfer and per-file HEAD/GET/PUT request costs should be considered; verification deliberately reads every file back. Do not activate if any expected file is missing or differs. No PostgreSQL keys change.

### 5.3 Activate and verify

After successful transfer, use a protected editor on `~/deploy/.env` to set the actual `ATTACHMENTS_STORAGE=s3`, `ATTACHMENTS_S3_BUCKET`, `AWS_REGION` and approved SDK credentials. Do not source `.env` as shell code or print secrets. Verify the deployed image contains this implementation, then recreate only the backend (restart alone does not reread env files):

```bash
cd ~/deploy
docker compose up -d --no-deps --force-recreate backend
docker compose ps
```

Check backend readiness and logs without exposing secrets. Use a disposable task and the usual UI to download/preview an existing migrated attachment, upload/download/preview a new PDF/image, confirm permission denial for a nonmember, delete the test attachment and verify it becomes inaccessible. Confirm the new object exists in S3, not a permanent file in the local volume. Verify restart persistence. The soft-deleted test file follows normal retention; do not manually delete it while its row exists. Re-enable CD and normal users only after successful verification. Retain the old volume and snapshot. Review the scheduled cleanup and billing afterwards.

### 5.4 Rollback

If S3 was never enabled and no S3-mode writes occurred, leave/restore `ATTACHMENTS_STORAGE=local` and recreate the backend. The old volume is intact. If S3 mode accepted any uploads (including smoke-test UI uploads), **do not simply change the provider back**: local storage would be missing new files. Stop the backend and freeze CD, take a fresh DB backup and local-volume snapshot, and export a **fresh** manifest of all current rows using §5.1. Use the same transfer script with `--direction to-local --apply` and the fresh snapshot's local directory. It verifies all existing files against S3 and restores missing files without overwriting existing ones. After SUCCESS, copy the verified staged local files into the original volume while stopped, preserving paths and ensuring the `spring` user owns them. Keep both backups and bucket intact. For example, with the fresh staging directory and existing deployment:

```bash
# After verification, no writes, and no local path conflicts:
docker run --rm -v sprintory-attachments:/data -v "$BACKUP/local":/verified:ro alpine \
  sh -c 'cp -an /verified/. /data/'
# Reuse existing deployment's documented ownership repair:
docker compose run --rm --no-deps --user root --entrypoint chown backend -R spring:spring /app/data/attachments
```

The staged local directory is a snapshot of the stopped volume plus verified missing files; do not stage it from an old backup. Confirm volume files and ownership again before switching `.env` to local and recreating the backend. If the source S3 objects are unavailable, keep the application stopped and recover from a coherent DB/object backup; a blind provider switch cannot recover missing data. No automatic rollback or delete. A future return to S3 requires repeating the verified migration using a fresh manifest.

## 6. Sources

- [Lightsail regions](https://docs.aws.amazon.com/lightsail/latest/userguide/understanding-regions-and-availability-zones-in-amazon-lightsail.html)
- [Lightsail IMDS](https://docs.aws.amazon.com/lightsail/latest/userguide/amazon-lightsail-configuring-instance-metadata-service.html)
- [AWS SDK for Java 2.x S3 examples](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/java_s3_code_examples.html)
- [AWS SDK default credential chain](https://docs.aws.amazon.com/sdk-for-java/latest/developer-guide/credentials-chain.html)
- [IAM best practices](https://docs.aws.amazon.com/IAM/latest/UserGuide/best-practices.html)
- [IAM users for workloads unable to use roles](https://docs.aws.amazon.com/IAM/latest/UserGuide/getting-started-workloads.html)
- [IAM Roles Anywhere](https://docs.aws.amazon.com/rolesanywhere/latest/userguide/introduction.html)
- [S3 security best practices](https://docs.aws.amazon.com/AmazonS3/latest/userguide/security-best-practices.html)
- [S3 HEAD and missing object permission behaviour](https://docs.aws.amazon.com/AmazonS3/latest/API/API_HeadObject.html)
- [S3 conditional writes](https://docs.aws.amazon.com/AmazonS3/latest/userguide/conditional-writes.html)
- [S3 pricing](https://aws.amazon.com/s3/pricing/)
- [AWS Free Tier](https://aws.amazon.com/free/)
- [LocalStack 4.12.0](https://blog.localstack.cloud/localstack-for-aws-release-v-4-12-0/)
