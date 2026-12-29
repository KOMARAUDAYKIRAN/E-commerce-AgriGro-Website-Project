import gzip
import hashlib
import importlib.util
import io
import json
from pathlib import Path
import tarfile
import tempfile
import unittest

def load(name,filename):
    spec=importlib.util.spec_from_file_location(name,Path(__file__).with_name(filename))
    module=importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module

preflight=load("preflight","public-preflight.py")
ops=load("ops","data-ops.py")

def valid():
    return {"JWT_SECRET":"0123456789abcdef"*4,
            "MYSQL_PASSWORD":"fedcba9876543210"*4,
            "MYSQL_ROOT_PASSWORD":"123456789abcdef0"*4,
            "CUSTOMER_DOMAIN":"shop.agrigro-demo.net","ADMIN_DOMAIN":"admin.agrigro-demo.net",
            "TLS_ISSUER":"operator@agrigro-demo.net",
            "PUBLIC_CORS_ORIGINS":"https://shop.agrigro-demo.net,https://admin.agrigro-demo.net",
            "ADMIN_ALLOWED_CIDRS":"192.0.2.10/32 2001:db8::/64",
            "PUBLIC_BIND_ADDRESS":"0.0.0.0"}

class LaunchOperationsTests(unittest.TestCase):
    def test_public_config_accepts_distinct_domains(self):
        self.assertEqual(preflight.validate(valid()),("shop.agrigro-demo.net","admin.agrigro-demo.net"))

    def test_reject_unsafe_config(self):
        for values in [{"TLS_ISSUER":"internal"},{"ADMIN_ALLOWED_CIDRS":"0.0.0.0/0"},
                       {"PUBLIC_CORS_ORIGINS":"*"},{"ADMIN_DOMAIN":"shop.agrigro-demo.net"},
                       {"CUSTOMER_DOMAIN":"shop.example.invalid"},{"JWT_SECRET":"short"},
                       {"MYSQL_PASSWORD":valid()["JWT_SECRET"]},{"PUBLIC_BIND_ADDRESS":"127.0.0.1"},
                       {"PUBLIC_HTTPS_PORT":"8443"}]:
            with self.subTest(values=values):
                with self.assertRaises(ValueError):
                    preflight.validate(dict(valid(),**values))

    def test_env_permissions_and_duplicate_keys(self):
        with tempfile.TemporaryDirectory() as tmp:
            path=Path(tmp)/".env.public"
            path.write_text("JWT_SECRET=one\n")
            path.chmod(0o644)
            with self.assertRaises(ValueError): preflight.read_env(path)
            path.chmod(0o600)
            self.assertEqual(preflight.read_env(path),{"JWT_SECRET":"one"})
            path.write_text("JWT_SECRET=one\nJWT_SECRET=two\n")
            with self.assertRaises(ValueError): preflight.read_env(path)

    def test_archive_integrity_and_traversal(self):
        with tempfile.TemporaryDirectory() as tmp:
            path=Path(tmp)
            with gzip.open(path/ops.DATABASE,"wb") as f: f.write(b"-- fixture\n")
            file=path/ops.UPLOADS
            with tarfile.open(file,"w:gz") as t:
                data=b"fixture"
                item=tarfile.TarInfo("./image.png");item.size=len(data)
                t.addfile(item,io.BytesIO(data))
            manifest={"version":1,"project":"fixture","row_counts":dict.fromkeys(ops.TABLES,0),
                      "upload_count":1,"sha256":{n:ops.sha(path/n) for n in (ops.DATABASE,ops.UPLOADS)}}
            (path/ops.MANIFEST).write_text(json.dumps(manifest))
            self.assertEqual(ops.verify(path)["upload_count"],1)
            with file.open("ab") as f: f.write(b"tampered")
            with self.assertRaises(ValueError): ops.verify(path)
            with tarfile.open(file,"w:gz") as t:
                item=tarfile.TarInfo("../evil.png");item.size=1
                t.addfile(item,io.BytesIO(b"x"))
            with self.assertRaises(ValueError): ops.validate_uploads(file)

if __name__=="__main__":
    unittest.main()
