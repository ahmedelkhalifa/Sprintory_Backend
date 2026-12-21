# Attachment storage and S3 cutover

The default provider is local filesystem (ATTACHMENTS_STORAGE=local, ATTACHMENTS_DIR). S3 is an optional adapter, not a public download mechanism. Store keys and bytes through AttachmentStorage; project files, task attachments, logos/avatars and handover use the storage boundary. Temp workspace remains writable in both modes. S3 uses the AWS SDK credential chain with ATTACHMENTS_S3_BUCKET and AWS_REGION; keep credentials outside Git. Bucket must be private, with restricted workload access only to the dedicated storage objects and inventory. No public ACL, presigned browser download or bucket CORS is required for server-mediated download. Do not configure age expiration on live data.

## Migration and recovery
The existing scripts/attachments_s3_migrate.py is an operator-only tool with an inventory dry run and checked transfer/verification in either direction. It does not roll back or remove objects. Inspect its actual CLI help before use. Do not enable S3 during startup before migrating local bytes. Stop writes/backend and suspend CD for cutover; keep DB running only as needed for a consistent inventory. Back up DB, original volume, all referenced keys (including not-yet-purged deleted metadata and handover keys as appropriate) and verify byte counts/checksums. Use mock adapters for unit tests; the migration script invokes AWS CLI v2 against standard AWS endpoints and is not an emulator tool. Use a dedicated test bucket with restricted real credentials for an authorized live cutover rehearsal. Transfer and verify every referenced source within the limitations below, preserve local bytes, then change runtime config and recreate backend. Test authorized previews, downloads and new uploads; if cutover fails, stop new writes and recover the authoritative bytes before changing provider back. Never assume local copy includes objects uploaded after S3 activation.

Storage cleanup removes purged soft-deleted objects and unreferenced objects older than its grace interval. Failed deletes/rollback cleanup are retried by scheduled cleanup. Keep IAM permission to list and read/write/delete necessary keys without public access. Backups must protect the DB and authoritative object bytes together; S3 durability is not an independent backup. Consult the current [migration script](../scripts/attachments_s3_migrate.py) and [test script](../scripts/test_attachments_s3_migrate.py) rather than improvising a bulk delete/copy command. See the [archived runbook](archive/s3-storage-docs.md) for historical cutover steps; verify them against the present environment before any use.

## Manifest-based transfer

The migration helper was written for the original task-attachment feature; it is **not a complete automatic migration of current Sprintory storage**. It accepts a CSV header of `storage_key,size_bytes`, unique lowercase UUID keys and byte lengths from 1 to 20 MiB. Current attachment references include:

- `task_attachments.storage_key` and `project_files.storage_key` (include soft-deleted metadata; sizes are in those rows).
- `users.avatar_key`, `projects.logo_key`, `workspaces.logo_key` (get actual size from authoritative storage; those rows carry keys, not size).
- `project_handover_jobs.storage_key` for unexpired READY jobs (these ZIPs can exceed the script’s 20 MiB input limit).

The reference union is implemented in [TaskAttachmentRepository.findAllStorageKeys](../src/main/java/team/sprintory_backend/attachment/repositories/TaskAttachmentRepository.java). Compare the full live-key set against the inventory. Any file outside the script's documented size or key constraints needs a separately reviewed verified transfer, or an explicitly managed expiration/recovery plan for generated exports. Do not start a provider switch with only a task-attachment manifest; that would leave other referenced files inaccessible.

For a validated manifest of eligible objects, on a stopped backend's staged storage snapshot:

~~~bash
python3 scripts/attachments_s3_migrate.py --help
python3 scripts/attachments_s3_migrate.py \
  --manifest "$BACKUP/manifest.csv" --local-dir "$BACKUP/local" \
  --bucket "$BUCKET" --region "$AWS_REGION" --direction to-s3
# Only after review of inventory, use the same command appended with --apply.
~~~

The dry run verifies manifest and destination inventory/sizes, not content. Apply downloads and compares SHA-256 for existing/migrated copies, refuses overwrites, prints verified keys and a final count, and never modifies the DB. Reverse with `--direction to-local` against a fresh coherent manifest and staging directory; never copy from an old snapshot alone.

## Implementation reference

- [attachment DTOs and enums](reference/dto/attachment.md).
- [AttachmentStorage](../src/main/java/team/sprintory_backend/attachment/storage/AttachmentStorage.java).
- [S3AttachmentStorage](../src/main/java/team/sprintory_backend/attachment/storage/S3AttachmentStorage.java).
- [LocalAttachmentStorage](../src/main/java/team/sprintory_backend/attachment/storage/LocalAttachmentStorage.java).
- [AttachmentCleanupJob](../src/main/java/team/sprintory_backend/attachment/services/AttachmentCleanupJob.java).
- Related: [attachments-docs](attachments-docs.md), [project-files-docs](project-files-docs.md), [deployment](deployment.md).
- [Source and test map](reference/implementation.md) · [Error codes](reference/errors.md).
