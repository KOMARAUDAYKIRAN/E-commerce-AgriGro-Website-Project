"""Quiesced backup and restore into a new isolated project, never in-place.

Only use backups from a trusted operator. SHA256 validates integrity, not provenance.
The caller owns stopping application writes and securely storing the resulting files.
"""
import argparse
import datetime
import gzip
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import subprocess
import tarfile
import tempfile
import uuid

ROOT=Path(__file__).resolve().parents[1]
TABLES=("users","product","cart","cart_item","orders","order_products","order_lines","pre_order","auction","bid")
DATABASE="database.sql.gz"
UPLOADS="uploads.tar.gz"
MANIFEST="manifest.json"

def command(project,env_file):
    return ["docker","compose","--project-name",project,"--env-file",str(env_file.resolve()),
            "-f",str(ROOT/"compose.yaml")]

def run(cmd, **kwargs):
    return subprocess.run(cmd,cwd=ROOT,check=True,**kwargs)

def capture(cmd):
    return run(cmd,stdout=subprocess.PIPE,text=True).stdout.strip()

def mysql(cmd,query):
    return run(cmd+["exec","-T","db","sh","-c",
        'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" -D "$MYSQL_DATABASE" -NB'],
        input=query,stdout=subprocess.PIPE,text=True).stdout.strip()

def counts(cmd):
    query=";".join("SELECT COUNT(*) FROM "+table for table in TABLES)+";"
    result=mysql(cmd,query).splitlines()
    if len(result)!=len(TABLES):
        raise ValueError("Unexpected database schema/count response.")
    return dict(zip(TABLES,map(int,result)))

def sha(path):
    hasher=hashlib.sha256()
    with path.open("rb") as file:
        for block in iter(lambda:file.read(1024*1024),b""):
            hasher.update(block)
    return hasher.hexdigest()

def validate_uploads(path):
    # Reject absolute paths, traversal, symlinks, links, devices and nested paths.
    names=set()
    with tarfile.open(path,"r:gz") as archive:
        for member in archive:
            p=PurePosixPath(member.name)
            if member.isdir() and str(p)==".":
                continue
            if p.is_absolute() or len(p.parts)!=1 or not member.isfile() or not re.fullmatch(
                    r"[a-zA-Z0-9_.-]+\.(?:png|jpe?g)",p.name,re.IGNORECASE) or p.name in names:
                raise ValueError("Unexpected path or non-raster entry in upload archive.")
            names.add(p.name)
    return len(names)

def verify(directory):
    data=json.loads((directory/MANIFEST).read_text())
    if data.get("version")!=1 or set(data.get("sha256",{}))!={DATABASE,UPLOADS}:
        raise ValueError("Unsupported backup manifest.")
    for name,digest in data["sha256"].items():
        path=directory/name
        if not path.is_file() or path.is_symlink() or sha(path)!=digest:
            raise ValueError("Backup integrity verification failed: "+name)
    with gzip.open(directory/DATABASE,"rb") as dump:
        # Read the full compressed stream to detect truncation/CRC failure.
        while dump.read(1024*1024):
            pass
    if validate_uploads(directory/UPLOADS)!=data["upload_count"]:
        raise ValueError("Unexpected upload count.")
    if set(data["row_counts"])!=set(TABLES):
        raise ValueError("Unexpected database manifest.")
    return data

def require_quiesced(cmd):
    if capture(cmd+["ps","--status","running","-q","backend"]):
        raise ValueError("Stop backend (and ingress) first to quiesce writes. Backup/restore will not stop services automatically.")
    if not capture(cmd+["ps","--status","running","-q","db"]):
        raise ValueError("Database must be running.")

def backup(cmd,project,destination):
    require_quiesced(cmd)
    if not capture(cmd+["ps","-a","-q","backend"]):
        raise ValueError("Existing backend container is required; refusing to back up an uninitialized project.")
    destination.mkdir(parents=True,exist_ok=True,mode=0o700)
    temp=Path(tempfile.mkdtemp(prefix=".agrigro-backup-",dir=destination))
    try:
        original_counts=counts(cmd)
        dump=cmd+["exec","-T","db","sh","-c",
            'MYSQL_PWD="$MYSQL_PASSWORD" mysqldump -u "$MYSQL_USER" --single-transaction --quick --skip-lock-tables --no-tablespaces --set-gtid-purged=OFF "$MYSQL_DATABASE"']
        with subprocess.Popen(dump,cwd=ROOT,stdout=subprocess.PIPE) as proc:
            with gzip.open(temp/DATABASE,"wb") as out:
                shutil.copyfileobj(proc.stdout,out)
            if proc.wait()!=0:
                raise ValueError("Database dump failed.")
        with (temp/UPLOADS).open("wb") as out:
            run(cmd+["run","--rm","--no-deps","-T","--entrypoint","sh","backend","-c",
                "tar -C /var/lib/agrigro/uploads -czf - ."],stdout=out)
        if counts(cmd)!=original_counts:
            raise ValueError("Database changed during backup. Quiesce all writers and retry.")
        timestamp=datetime.datetime.now(datetime.timezone.utc).strftime("%Y%m%dT%H%M%SZ")
        manifest={"version":1,"project":project,"created_utc":timestamp,"row_counts":original_counts,
                  "upload_count":validate_uploads(temp/UPLOADS),
                  "sha256":{name:sha(temp/name) for name in (DATABASE,UPLOADS)}}
        (temp/MANIFEST).write_text(json.dumps(manifest,indent=2)+"\n")
        verify(temp)
        final=destination/("agrigro-backup-"+timestamp+"-"+uuid.uuid4().hex[:8])
        temp.rename(final)
        print(final.resolve())
    except BaseException:
        shutil.rmtree(temp)
        raise

def restore(cmd,project,confirmation,directory):
    if not project.startswith("agrigro-restore-") or confirmation!=project:
        raise ValueError("Restore target must be a new agrigro-restore-* project and explicitly confirmed.")
    data=verify(directory)
    if data.get("project")==project:
        raise ValueError("Refusing in-place restore.")
    require_quiesced(cmd)
    if capture(cmd+["ps","-a","-q","backend"]):
        raise ValueError("Restore target must not have an existing backend container.")
    if any(counts(cmd).values()):
        raise ValueError("Restore target database is not empty.")
    runner=cmd+["run","--rm","--no-deps","-T","--entrypoint","sh","backend","-c"]
    run(runner+['test -z "$(ls -A /var/lib/agrigro/uploads)"'])
    # The baseline schema is empty. The trusted dump can replace its tables.
    with gzip.open(directory/DATABASE,"rb") as source:
        with subprocess.Popen(cmd+["exec","-T","db","sh","-c",
            'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" "$MYSQL_DATABASE"'],
            cwd=ROOT,stdin=subprocess.PIPE) as proc:
            shutil.copyfileobj(source,proc.stdin)
            proc.stdin.close()
            if proc.wait()!=0:
                raise ValueError("Restore failed; discard this isolated target before retrying.")
    with (directory/UPLOADS).open("rb") as source:
        run(runner+["tar -xzf - -C /var/lib/agrigro/uploads"],stdin=source)
    if counts(cmd)!=data["row_counts"]:
        raise ValueError("Restored row counts differ from backup.")
    restored=capture(runner+["find /var/lib/agrigro/uploads -type f | wc -l"])
    if int(restored)!=data["upload_count"]:
        raise ValueError("Restored upload count differs from backup.")
    print("PASS: restored database row counts and upload count match manifest. Start isolated staging and verify actual application/read access.")

def main():
    os.umask(0o077)
    parser=argparse.ArgumentParser()
    parser.add_argument("--project",required=True)
    parser.add_argument("--env-file",required=True,type=Path)
    actions=parser.add_subparsers(dest="action",required=True)
    b=actions.add_parser("backup")
    b.add_argument("destination",type=Path)
    r=actions.add_parser("restore")
    r.add_argument("backup_directory",type=Path)
    r.add_argument("--confirm-empty-project",required=True)
    args=parser.parse_args()
    if not re.fullmatch(r"[a-z0-9][a-z0-9_-]*",args.project) or not args.env_file.is_file():
        raise SystemExit("Set a valid explicit Compose project and existing protected env file.")
    cmd=command(args.project,args.env_file)
    try:
        if args.action=="backup":
            backup(cmd,args.project,args.destination.resolve())
        else:
            restore(cmd,args.project,args.confirm_empty_project,args.backup_directory.resolve())
    except (OSError,ValueError,subprocess.CalledProcessError,tarfile.TarError,KeyError) as err:
        raise SystemExit("Data operation failed: "+str(err)) from None

if __name__=="__main__":
    main()
