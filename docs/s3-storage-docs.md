# File storage and Amazon S3

## Overview

Sprintory stores uploaded files in one of two places:

| Storage | When to use it |
| --- | --- |
| **Local folder** (default) | Development, or one server with enough disk space |
| **Amazon S3** | When files should not depend on the server's disk |

All files use the same storage: task attachments, project files, profile pictures, logos and handover packages. For users nothing changes, because every download still goes through the backend and its access checks. Files in S3 are never public.

Only one storage is active at a time. **Changing the setting does not move existing files.** They must be copied first, as described below.

## Settings

| Variable | Default | Meaning |
| --- | --- | --- |
| `ATTACHMENTS_STORAGE` | `local` | `local` or `s3` |
| `ATTACHMENTS_DIR` | `./data/attachments` | The local folder. With S3 it is still needed for uploads in progress. |
| `ATTACHMENTS_S3_BUCKET` | – | The bucket name (S3 only) |
| `AWS_REGION` | – | The bucket's region, for example `eu-central-1` (S3 only) |

The AWS login is found the usual AWS way: temporary credentials from the environment, or `AWS_ACCESS_KEY_ID` and `AWS_SECRET_ACCESS_KEY`. Never put credentials in the repository.

## How it works

- A file is saved under a random id. The original name is kept only in the database and is shown to users.
- Locally the path is `ab/cd/<id>`, and in S3 it is `attachments/ab/cd/<id>`. `ab` and `cd` are the first characters of the id.
- If saving to the database fails, the stored file is removed again.
- Every night at 04:10 a job removes attachments that were deleted more than 30 days ago, and files that nothing refers to any more. Files younger than one day are left alone.

## Setting up S3

1. Create a **general purpose bucket** only for Sprintory, close to your server.
2. Keep all **Block Public Access** settings on, and leave access lists (ACLs) disabled. No website, public policy or CORS rule is needed.
3. Don't add a rule that deletes old files automatically. The backend decides what can be deleted.
4. Create an AWS identity for the backend with only these rights:

   ```json
   {
     "Version": "2012-10-17",
     "Statement": [
       {
         "Effect": "Allow",
         "Action": ["s3:ListBucket", "s3:GetBucketLocation"],
         "Resource": "arn:aws:s3:::YOUR_BUCKET"
       },
       {
         "Effect": "Allow",
         "Action": ["s3:GetObject", "s3:PutObject", "s3:DeleteObject"],
         "Resource": "arn:aws:s3:::YOUR_BUCKET/attachments/*"
       }
     ]
   }
   ```

5. Set a cost alert in AWS.

**A new installation without files** only needs the settings above. If there are already files, move them first.

## Moving existing files to S3

The script [attachments_s3_migrate.py](../scripts/attachments_s3_migrate.py) copies files in either direction and compares every copy with the original. It never deletes or overwrites anything, and it does not change the database. It needs Python 3 and the AWS CLI version 2.

Plan a time when nobody uses the system. Read all steps before you start, and try them with a test bucket first.

### 1. Stop changes and make a backup

Turn off automatic releases, so that no new version starts during the move. Then, on the server:

```bash
set -euo pipefail
umask 077
cd ~/deploy
BACKUP="$HOME/backups/s3-move-$(date +%Y%m%d_%H%M%S)"
mkdir -p "$BACKUP/local"

docker compose stop backend

docker compose exec -T db sh -c 'pg_dump -Fc -U "$POSTGRES_USER" "$POSTGRES_DB"' > "$BACKUP/database.dump"
docker run --rm -v sprintory-attachments:/data:ro alpine tar -czf - -C /data . > "$BACKUP/files.tar.gz"
tar -xzf "$BACKUP/files.tar.gz" -C "$BACKUP/local"
```

### 2. List the files to copy

The script needs a CSV file with the columns `storage_key,size_bytes`. The keys are in these places:

| Table and column | Size |
| --- | --- |
| `task_attachments.storage_key` | In `size_bytes` |
| `project_files.storage_key` | In `size_bytes` |
| `users.avatar_key`, `projects.logo_key`, `workspaces.logo_key` | Not in the database |
| `project_handover_jobs.storage_key`, for packages that are ready and not expired | Can be larger than 20 MB |

Include attachments and project files that are marked as deleted, because their files still exist. This command collects all keys and takes the sizes from the copied files:

```bash
docker compose exec -T db sh -c 'psql -X -At -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"' > "$BACKUP/keys.txt" <<'SQL'
select storage_key from task_attachments
union select storage_key from project_files
union select avatar_key from users where avatar_key is not null
union select logo_key from projects where logo_key is not null
union select logo_key from workspaces where logo_key is not null
union select storage_key from project_handover_jobs
  where status = 'READY' and expires_at > now() and storage_key is not null;
SQL

echo "storage_key,size_bytes" > "$BACKUP/manifest.csv"
while read -r key; do
  file="$BACKUP/local/${key:0:2}/${key:2:2}/$key"
  if [ ! -f "$file" ]; then echo "MISSING $key"; continue; fi
  echo "$key,$(stat -c %s "$file")" >> "$BACKUP/manifest.csv"
done < "$BACKUP/keys.txt"
```

- If a file is reported as `MISSING`, stop and find out why.
- The script refuses files over 20 MB, which can only be handover packages. Remove such a line from the CSV and either copy that file yourself or create the package again later.

### 3. Copy and compare

First look at what would happen:

```bash
python3 scripts/attachments_s3_migrate.py \
  --manifest "$BACKUP/manifest.csv" --local-dir "$BACKUP/local" \
  --bucket "$BUCKET" --region "$AWS_REGION" --direction to-s3
```

This only compares names and sizes. If the numbers are right, run the same command with `--apply` at the end. It copies the files and downloads each one again to compare it. The last line must say `SUCCESS` with the same number of files as in the CSV. If the script stops, fix the problem and run it again. Files that are already copied are not uploaded twice.

### 4. Switch over

Set `ATTACHMENTS_STORAGE=s3`, the bucket, the region and the AWS credentials in `~/deploy/.env`, then create the backend container again:

```bash
docker compose up -d --no-deps --force-recreate backend
```

Check that you can open an old attachment, a profile picture and a logo, and that a new upload works. Then turn automatic releases on again. Keep the old volume and the backup for some time.

## Going back to local files

If nothing has been uploaded since the switch, set `ATTACHMENTS_STORAGE=local` and create the container again.

**If there were new uploads, those files exist only in S3.** Then:

1. Stop the backend and make a new backup of the database and the volume as in step 1.
2. Create a new list of keys. For files that exist only in S3, take the size from the bucket.
3. Run the script with `--direction to-local --apply`.
4. Copy the result into the volume and give the files to the backend's user:

   ```bash
   docker run --rm -v sprintory-attachments:/data -v "$BACKUP/local":/verified:ro alpine \
     sh -c 'cp -an /verified/. /data/'
   docker compose run --rm --no-deps --user root --entrypoint chown backend \
     -R spring:spring /app/data/attachments
   ```

5. Change the setting and create the container again.

## Backups

S3 is not a backup. A file that is deleted by mistake is gone there too. Back up the database and the files together, see [deployment](deployment.md#backups).

## For developers

- **One interface:** [AttachmentStorage](../src/main/java/team/sprintory_backend/attachment/storage/AttachmentStorage.java), implemented by [LocalAttachmentStorage](../src/main/java/team/sprintory_backend/attachment/storage/LocalAttachmentStorage.java) and [S3AttachmentStorage](../src/main/java/team/sprintory_backend/attachment/storage/S3AttachmentStorage.java).
- **New places that store files** must add their key column to `findAllStorageKeys` in [TaskAttachmentRepository](../src/main/java/team/sprintory_backend/attachment/repositories/TaskAttachmentRepository.java). Otherwise the nightly [AttachmentCleanupJob](../src/main/java/team/sprintory_backend/attachment/services/AttachmentCleanupJob.java) deletes the files. Add it to the list on this page too.
- **Testing:** see [tests](integration-tests.md#outside-services) for the S3 tests.

**Related guides:** [Task attachments](attachments-docs.md) · [Project files](project-files-docs.md) · [Avatars and logos](images-docs.md) · [Deployment](deployment.md)
