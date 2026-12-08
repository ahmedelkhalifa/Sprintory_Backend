import tempfile
import unittest
from pathlib import Path
from contextlib import redirect_stdout
from io import StringIO
from unittest.mock import patch

import attachments_s3_migrate as migration

KEY = "3fa2b6c1-0d4e-4f7a-9b8c-1d2e3f4a5b6c"
OTHER = "4fa2b6c1-0d4e-4f7a-9b8c-1d2e3f4a5b6c"
DATA = b"abcdef"


def name(key):
    return "attachments/" + migration.relative_path(key).as_posix()


class FakeAws:
    def __init__(self):
        self.objects = {}
        self.puts = []
        self.gets = []

    def inventory(self):
        return {key: len(content) for key, content in self.objects.items()}

    def put(self, key, path):
        assert key not in self.objects, "Never overwrite an existing destination"
        self.objects[key] = path.read_bytes()
        self.puts.append(key)

    def get(self, key, path):
        path.write_bytes(self.objects[key])
        self.gets.append(key)


class MigrationTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.aws = FakeAws()
        self.rows = {KEY: len(DATA)}

    def local(self, key=KEY, data=DATA):
        path = self.root / migration.relative_path(key)
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)
        return path

    def transfer(self, direction="to-s3", apply=True):
        with redirect_stdout(StringIO()):
            migration.transfer(self.rows, self.root, self.aws, direction, apply)

    def test_inventory_does_not_transfer(self):
        self.local()
        self.transfer(apply=False)
        self.assertEqual(self.aws.puts, [])
        self.assertEqual(self.aws.gets, [])

    def test_upload_and_verify_then_resume(self):
        path = self.local()
        self.transfer()
        self.transfer()
        self.assertEqual(self.aws.objects[name(KEY)], DATA)
        self.assertEqual(self.aws.puts, [name(KEY)])
        self.assertEqual(self.aws.gets, [name(KEY), name(KEY)])
        self.assertEqual(path.read_bytes(), DATA)

    def test_equal_size_conflict_stops_before_new_put(self):
        self.local()
        self.local(OTHER)
        self.rows[OTHER] = len(DATA)
        self.aws.objects[name(KEY)] = b"ABCDEF"
        with self.assertRaisesRegex(ValueError, "SHA-256 mismatch"):
            self.transfer()
        self.assertEqual(self.aws.puts, [])
        self.assertEqual(self.aws.objects[name(KEY)], b"ABCDEF")

    def test_missing_source_stops_before_new_put(self):
        self.local()
        self.rows[OTHER] = len(DATA)
        with self.assertRaisesRegex(ValueError, "Missing or wrong-sized"):
            self.transfer()
        self.assertEqual(self.aws.puts, [])

    def test_rollback_restores_missing_and_keeps_existing(self):
        path = self.local()
        self.rows[OTHER] = len(DATA)
        self.aws.objects = {name(KEY): DATA, name(OTHER): b"newwww"}
        self.transfer("to-local")
        self.assertEqual(path.read_bytes(), DATA)
        self.assertEqual((self.root / migration.relative_path(OTHER)).read_bytes(), b"newwww")
        self.assertEqual(self.aws.puts, [])

    def test_rollback_does_not_overwrite_conflicting_local_file(self):
        path = self.local(data=b"ABCDEF")
        self.aws.objects[name(KEY)] = DATA
        with self.assertRaisesRegex(ValueError, "SHA-256 mismatch"):
            self.transfer("to-local")
        self.assertEqual(path.read_bytes(), b"ABCDEF")

    def test_symlink_refused(self):
        path = self.local()
        path.unlink()
        path.symlink_to(self.root / "nonexistent")
        with self.assertRaisesRegex(ValueError, "symlink"):
            self.transfer()

    def test_manifest_validation(self):
        csv = self.root / "manifest.csv"
        csv.write_text(f"storage_key,size_bytes\n{KEY},6\n")
        self.assertEqual(migration.manifest(csv), self.rows)
        for invalid in [f"{KEY},6\n{KEY},6", "../path,6", f"{KEY},0"]:
            csv.write_text("storage_key,size_bytes\n" + invalid + "\n")
            with self.assertRaises(ValueError):
                migration.manifest(csv)

    def test_aws_put_has_overwrite_guard_and_encryption(self):
        aws = migration.Aws("private-bucket", "eu-central-1")
        path = self.local()
        with patch.object(aws, "call") as call:
            aws.put(name(KEY), path)
            call.assert_called_once_with("put-object", "--key", name(KEY), "--body", str(path),
                                         "--if-none-match", "*", "--server-side-encryption", "AES256")


if __name__ == "__main__":
    unittest.main()
