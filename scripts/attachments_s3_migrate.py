#!/usr/bin/env python3
"""Offline attachment transfer, keyed by an authoritative DB CSV; no deletes/overwrites.
Requires AWS CLI v2 and credentials supplied by the operator. Run with all backend
instances stopped. See docs/s3-storage-docs.md. Does not read or modify the DB.
"""
import argparse
import csv
import hashlib
import json
import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

UUID = re.compile(r"[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")


def manifest(path):
    rows = {}
    with path.open(newline="", encoding="utf-8") as source:
        reader = csv.DictReader(source)
        if reader.fieldnames != ["storage_key", "size_bytes"]:
            raise ValueError("Expected CSV columns: storage_key,size_bytes")
        for row in reader:
            key = row["storage_key"]
            if not UUID.fullmatch(key) or key in rows:
                raise ValueError("Invalid or duplicate storage key in manifest")
            size = int(row["size_bytes"])
            if size < 1 or size > 20 * 1024 * 1024:
                raise ValueError(f"Invalid stored size for {key}")
            rows[key] = size
    return rows


def relative_path(key):
    if not UUID.fullmatch(key):
        raise ValueError("Invalid attachment key")
    return Path(key[:2], key[2:4], key)


def digest(path):
    h = hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(1024 * 1024), b""):
            h.update(block)
    return h.hexdigest()


def check_local(root, key, size, allow_missing=False):
    rel = relative_path(key)
    path = root / rel
    # Do not follow symlinks, including dangling links or redirected parent directories.
    if any((root / p).is_symlink() for p in (rel, rel.parent, rel.parent.parent)):
        raise ValueError(f"Unexpected symlink for {key}")
    if allow_missing and not path.exists():
        return None
    if not path.is_file() or path.stat().st_size != size:
        raise ValueError(f"Missing or wrong-sized local file: {key}")
    return path


class Aws:
    def __init__(self, bucket, region):
        self.bucket = bucket
        self.region = region

    def call(self, operation, *args):
        env = dict(os.environ, AWS_PAGER="", AWS_CLI_AUTO_PROMPT="off", AWS_IGNORE_CONFIGURED_ENDPOINT_URLS="true")
        result = subprocess.run(["aws", "s3api", operation, "--bucket", self.bucket,
                                 "--region", self.region, "--output", "json", *args],
                                capture_output=True, text=True, env=env, timeout=180)
        if result.returncode:
            # Don't print raw AWS errors/URLs or credential-bearing environment values.
            raise RuntimeError(f"AWS {operation} failed (exit {result.returncode}); check credentials, region and permissions")
        return json.loads(result.stdout) if result.stdout.strip() else {}

    def inventory(self):
        # CLI auto-paginates; do not pass --no-paginate. Only the dedicated prefix is relevant.
        response = self.call("list-objects-v2", "--prefix", "attachments/")
        return {item["Key"]: item["Size"] for item in (response.get("Contents") or [])}

    def put(self, object_name, path):
        self.call("put-object", "--key", object_name, "--body", str(path),
                  "--if-none-match", "*", "--server-side-encryption", "AES256")

    def get(self, object_name, path):
        self.call("get-object", "--key", object_name, "--checksum-mode", "ENABLED", str(path))


def transfer(rows, root, aws, direction, apply=False):
    if not root.is_dir():
        raise ValueError("Local directory must already exist")
    # Validate the whole manifest before copying anything. Include soft-deleted rows.
    local = {key: check_local(root, key, size, allow_missing=direction == "to-local")
             for key, size in rows.items()}
    remote = aws.inventory()
    for key, size in rows.items():
        name = "attachments/" + relative_path(key).as_posix()
        if name in remote and remote[name] != size:
            raise ValueError(f"Wrong-sized S3 object: {key}")
        if direction == "to-local" and name not in remote:
            raise ValueError(f"Missing S3 object: {key}")
    pending = sum(("attachments/" + relative_path(key).as_posix()) not in remote
                  if direction == "to-s3" else local[key] is None for key in rows)
    print(f"Manifest: {len(rows)} files, {sum(rows.values())} bytes; {pending} missing at destination.", flush=True)
    if not apply:
        print("Inventory only. No bytes transferred; use --apply for byte-level verification and copying.")
        return
    # Verify existing destination objects *before* copying any missing objects. Never overwrite.
    ordered = sorted(rows, key=lambda key: (("attachments/" + relative_path(key).as_posix()) not in remote
                                            if direction == "to-s3" else local[key] is None))
    with tempfile.TemporaryDirectory(prefix="sprintory-s3-") as temp:
        for key in ordered:
            size = rows[key]
            name = "attachments/" + relative_path(key).as_posix()
            if direction == "to-s3" and name not in remote:
                aws.put(name, local[key])
            downloaded = Path(temp) / key
            aws.get(name, downloaded)
            if downloaded.stat().st_size != size:
                raise ValueError(f"Downloaded size mismatch: {key}")
            if local[key] is not None:
                if digest(downloaded) != digest(local[key]):
                    raise ValueError(f"SHA-256 mismatch: {key}; destination not overwritten")
            else:
                dest = root / relative_path(key)
                dest.parent.mkdir(parents=True, exist_ok=True)
                # Atomic create without overwriting an existing file, even if a race occurs.
                with tempfile.NamedTemporaryFile(dir=dest.parent, delete=False) as staged:
                    stage = Path(staged.name)
                try:
                    with downloaded.open("rb") as src, stage.open("wb") as out:
                        for block in iter(lambda: src.read(1024 * 1024), b""):
                            out.write(block)
                    if digest(stage) != digest(downloaded):
                        raise ValueError(f"Restored file hash mismatch: {key}")
                    os.link(stage, dest)
                finally:
                    stage.unlink(missing_ok=True)
            downloaded.unlink()
            print(f"Verified {key}", flush=True)
    print(f"SUCCESS: {len(rows)} files verified. No source files or objects deleted.", flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--manifest", type=Path, required=True)
    parser.add_argument("--local-dir", type=Path, required=True)
    parser.add_argument("--bucket", required=True)
    parser.add_argument("--region", required=True)
    parser.add_argument("--direction", required=True, choices=["to-s3", "to-local"])
    parser.add_argument("--apply", action="store_true", help="Copy missing files and verify byte contents")
    args = parser.parse_args()
    try:
        transfer(manifest(args.manifest), args.local_dir.resolve(strict=True), Aws(args.bucket, args.region),
                 args.direction, args.apply)
    except (ValueError, RuntimeError, OSError, subprocess.SubprocessError) as e:
        print(f"STOP: {e}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
