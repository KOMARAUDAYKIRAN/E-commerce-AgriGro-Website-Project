"""Disposable HTTPS ingress and backup/restore drill. No public DNS or live data."""
import datetime as dt
import json
import os
from pathlib import Path
import struct
import subprocess
import tempfile
import time
import urllib.request
import uuid
import zlib

if os.getenv("AGRIGRO_LAUNCH_TEST")!="yes":
    raise SystemExit("Only run in the isolated launch-readiness CI workflow.")

ROOT=Path(__file__).resolve().parents[1]
PUBLIC_ENV=ROOT/".env.public-ci"
RESTORE_ENV=ROOT/".env.restore-ci"
PROJECT="agrigropublicci"
RESTORE="agrigro-restore-ci"
PUB=["docker","compose","--project-name",PROJECT,"--env-file",str(PUBLIC_ENV),
     "-f","compose.yaml","-f","compose.public.yaml"]
RST=["docker","compose","--project-name",RESTORE,"--env-file",str(RESTORE_ENV),"-f","compose.yaml"]
SHOP="shop.agrigro.test"
ADMIN="admin.agrigro.test"
PORT=18443
RUN=uuid.uuid4().hex[:10]
PASSWORD="launch-fixture-"+uuid.uuid4().hex
BUYER="launch-buyer-"+RUN
ADMIN_USER="launch-admin-"+RUN
FARMER="launch-farmer-"+RUN
HARVEST="Backup harvest "+RUN

def run(args,**kwargs):
    return subprocess.run(args,cwd=ROOT,check=True,**kwargs)

def sql(cmd,query):
    return run(cmd+["exec","-T","db","sh","-c",
                    'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" -D "$MYSQL_DATABASE" -NB'],
               input=query,stdout=subprocess.PIPE,text=True).stdout.strip()

def png_fixture():
    def chunk(kind,payload):
        return struct.pack(">I",len(payload))+kind+payload+struct.pack(">I",zlib.crc32(kind+payload))
    return b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",2,2,8,2,0,0,0))+chunk(
        b"IDAT",zlib.compress((b"\x00"+b"\x30\xa0\x30"*2)*2))+chunk(b"IEND",b"")

def status_equal(status,expected):
    assert status==expected,(status,expected)

def cred(name):
    return {"username":name,"password":PASSWORD}

with tempfile.TemporaryDirectory(prefix="agrigro-launch-") as part:
    tmp=Path(part)
    ca=tmp/"root.crt"
    conf=json.loads(run(PUB+["config","--format","json"],capture_output=True,text=True).stdout)
    assert all(not conf["services"][name].get("ports") for name in ("db","backend","gateway"))
    assert len(conf["services"]["tls"]["ports"])==2
    run(PUB+["exec","-T","tls","caddy","validate","--config","/etc/caddy/Caddyfile","--adapter","caddyfile"])
    for _ in range(60):
        proc=subprocess.run(PUB+["exec","-T","tls","cat","/data/caddy/pki/authorities/local/root.crt"],
                            cwd=ROOT,capture_output=True)
        if proc.returncode==0 and b"BEGIN CERTIFICATE" in proc.stdout:
            ca.write_bytes(proc.stdout)
            break
        time.sleep(2)
    assert ca.exists(),"Internal CA did not initialize"
    def req(host,path,body=None,token=None,extra=None,forms=None,secure=True):
        port=PORT if secure else 18080
        scheme="https" if secure else "http"
        origin=f"{scheme}://{host}:{port}"
        head=tmp/"headers"; output=tmp/"body"
        cmd=["curl","--noproxy","*","--silent","--show-error","--max-time","12",
             "--resolve",f"{host}:{port}:127.0.0.1","--cacert",str(ca),
             "--dump-header",str(head),"--output",str(output),"--write-out","%{http_code}",origin+path]
        if token:
            cmd+=["-H","Authorization: Bearer "+token]
        if extra:
            for key,value in extra.items():
                cmd+=["-H",key+": "+value]
        if body is not None:
            cmd+=["-H","Content-Type: application/json","-H","Origin: "+origin,"--data",json.dumps(body)]
        if forms is not None:
            cmd+=["-H","Origin: "+origin]
            for key,value in forms.items():
                cmd+=["-F",key+"="+value]
        response=run(cmd,stdout=subprocess.PIPE,text=True)
        return int(response.stdout),output.read_bytes(),head.read_text().lower()
    for _ in range(90):
        try:
            code,data,_=req(SHOP,"/api/health")
            if code==200 and json.loads(data)=={"status":"UP"}:
                break
        except (subprocess.CalledProcessError,ValueError):
            pass
        time.sleep(2)
    else:
        raise AssertionError("TLS-backed database health did not become ready")
    code,_,headers=req(SHOP,"/login.html",secure=False)
    assert code in (301,308) and "location: https://"+SHOP in headers
    code,data,headers=req(SHOP,"/login.html")
    status_equal(code,200)
    assert b"api-config.js" in data and "strict-transport-security: max-age=300" in headers
    code,data,_=req(ADMIN,"/")
    status_equal(code,200)
    assert b'id="root"' in data
    print("PASS: verified internal-CA HTTPS for both hostnames, HTTP redirect, HSTS, private database/backend/gateway ports",flush=True)

    assert sql(PUB,"SELECT COUNT(*) FROM users;")=="0","Test stack is not empty"
    for name in (BUYER,ADMIN_USER):
        status_equal(req(SHOP,"/api/signup",dict(cred(name),email=name+"@example.invalid"))[0],201)
    assert sql(PUB,"UPDATE users SET role='ADMIN',auth_version=auth_version+1 WHERE username='"+ADMIN_USER+
               "' AND role='BUYER'; SELECT ROW_COUNT();")=="1"
    code,data,_=req(SHOP,"/api/login",cred(BUYER))
    status_equal(code,200)
    buyer_jwt=json.loads(data)["jwt"]
    status_equal(req(SHOP,"/api/account/me",token=buyer_jwt)[0],200)
    status_equal(req(SHOP,"/api/login",cred(ADMIN_USER),extra={"X-Forwarded-Host":ADMIN})[0],400)
    code,data,_=req(ADMIN,"/api/login",cred(ADMIN_USER))
    status_equal(code,200)
    admin_jwt=json.loads(data)["jwt"]
    status_equal(req(ADMIN,"/api/users",token=admin_jwt)[0],200)
    status_equal(req(SHOP,"/api/users",token=admin_jwt,extra={"X-Forwarded-Host":ADMIN,"Forwarded":"host="+ADMIN})[0],403)
    status_equal(req(ADMIN,"/api/users",dict(cred(FARMER),email=FARMER+"@example.invalid",role="FARMER"),token=admin_jwt)[0],201)
    code,data,_=req(SHOP,"/api/login",cred(FARMER))
    status_equal(code,200)
    farmer_jwt=json.loads(data)["jwt"]
    print("PASS: buyer and farmer sessions work over HTTPS; admin login/token rejected on customer host; admin origin provisions farmer",flush=True)

    image=tmp/"sample.png";image.write_bytes(png_fixture())
    code,data,_=req(SHOP,"/api/products/preOrderUpload",token=farmer_jwt,forms={
        "name":HARVEST,"description":"Backup fixture","expectedPrice":"18.25",
        "expectedHarvestDate":(dt.date.today()+dt.timedelta(days=30)).isoformat(),
        "image":"@"+str(image)+";type=image/png"})
    status_equal(code,201)
    product=json.loads(data)
    uploaded=product["imageUrl"]
    code,upload_bytes,_=req(SHOP,uploaded)
    status_equal(code,200)
    assert upload_bytes.startswith(b"\x89PNG\r\n\x1a\n")

    # Change only the disposable Caddy config: a spoofed forwarded header cannot bypass the denied peer.
    run(PUB+["exec","-T","-e","ADMIN_ALLOWED_CIDRS=192.0.2.1/32","tls","caddy","reload",
             "--config","/etc/caddy/Caddyfile","--adapter","caddyfile"])
    status_equal(req(ADMIN,"/api/users",token=admin_jwt,extra={
        "X-Forwarded-For":"192.0.2.1","X-AgriGro-Client-IP":"192.0.2.1"})[0],403)
    run(PUB+["exec","-T","tls","caddy","reload","--config","/etc/caddy/Caddyfile","--adapter","caddyfile"])
    status_equal(req(ADMIN,"/api/users",token=admin_jwt)[0],200)
    limited=False
    for i in range(35):
        code,_,_=req(SHOP,"/api/login",{"username":BUYER,"password":"wrong-secret"},extra={
            "X-Forwarded-For":f"192.0.2.{i+1}","X-AgriGro-Client-IP":f"192.0.2.{i+1}"})
        if code==429:
            limited=True
            break
        status_equal(code,400)
    assert limited,"Spoofed headers unexpectedly bypassed rate limiting"
    print("PASS: disallowed admin peer denied even with spoofed headers; real-peer auth throttling enforced",flush=True)

    # Quiesce only this disposable project's application and back up its DB + actual uploaded PNG.
    run(PUB+["stop","tls","gateway","backend"])
    backup=run(["python3","deploy/data-ops.py","--project",PROJECT,"--env-file",str(PUBLIC_ENV),
                "backup",str(tmp/"backups")],capture_output=True,text=True).stdout.strip()
    directory=Path(backup.splitlines()[-1])
    manifest=json.loads((directory/"manifest.json").read_text())
    assert manifest["row_counts"]["users"]==3 and manifest["row_counts"]["product"]==1
    assert manifest["upload_count"]==1
    run(RST+["up","-d","--wait","db"])
    run(RST+["build","backend"])
    run(["python3","deploy/data-ops.py","--project",RESTORE,"--env-file",str(RESTORE_ENV),
         "restore",str(directory),"--confirm-empty-project",RESTORE])
    # Restore has new credentials, and the private isolated baseline validates again on application start.
    run(RST+["up","--build","-d","backend","gateway"])
    base="http://127.0.0.1:8080"
    for _ in range(90):
        try:
            with urllib.request.urlopen(base+"/api/health",timeout=5) as response:
                if json.load(response)=={"status":"UP"}:
                    break
        except (OSError,ValueError):
            pass
        time.sleep(2)
    else:
        raise AssertionError("Restored application did not become healthy")
    def local(path,payload=None,token=None):
        headers={}
        if payload is not None: headers["Content-Type"]="application/json"
        if token: headers["Authorization"]="Bearer "+token
        with urllib.request.urlopen(urllib.request.Request(base+path,
            data=json.dumps(payload).encode() if payload is not None else None,headers=headers),timeout=10) as response:
            return response.read()
    restored=json.loads(local("/api/login",cred(FARMER)))["jwt"]
    account=json.loads(local("/api/account/me",token=restored))
    assert account["role"]=="FARMER"
    products=json.loads(local("/api/farmer/products",token=restored))
    assert any(p["name"]==HARVEST and p["imageUrl"]==uploaded for p in products)
    assert local(uploaded)==upload_bytes
    print("PASS: quiesced backup, checksum validation, separate empty-project restore, schema validation, restored farmer login/product and byte-identical uploaded image",flush=True)
