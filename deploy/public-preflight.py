"""Validate a private public-deployment env file and (optionally) rendered Compose.
Never prints secret values, starts containers, or edits DNS.
"""
import argparse
import ipaddress
import json
import os
from pathlib import Path
import re
import subprocess

HOST = re.compile(r"(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?")
SECRET = re.compile(r"[0-9a-fA-F]{64}")
ROOT = Path(__file__).resolve().parents[1]

def read_env(path):
    if not path.is_file() or path.is_symlink() or path.stat().st_mode & 0o077:
        raise ValueError("Use a regular private env file (chmod 600).")
    result = {}
    for line in path.read_text().splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        if "=" not in line:
            raise ValueError("Expected simple KEY=value lines in deployment file.")
        key, value = line.split("=",1)
        if not re.fullmatch(r"[A-Z_][A-Z0-9_]*", key) or key in result:
            raise ValueError("Invalid or duplicate env key.")
        # Keep the production env format unambiguous between validation and Compose.
        if value.startswith(("'", '"')) or "${" in value or " #" in value:
            raise ValueError("Use unquoted literal env values without inline comments or expansion.")
        result[key] = value.strip()
    return result

def is_hostname(value):
    reserved = (".invalid", ".test", ".localhost", ".example", ".local",
                "example.com", "example.net", "example.org")
    return bool(HOST.fullmatch(value)) and not value.endswith(reserved)

def validate(config):
    secret_names = ("JWT_SECRET","MYSQL_PASSWORD","MYSQL_ROOT_PASSWORD")
    secrets = [config.get(k,"") for k in secret_names]
    if not all(SECRET.fullmatch(v) and len(set(v.lower())) >= 8 for v in secrets) or len(set(secrets)) != 3:
        raise ValueError("Generate three independent 64-hex-character secrets using openssl rand -hex 32.")
    customer, admin = config.get("CUSTOMER_DOMAIN",""),config.get("ADMIN_DOMAIN","")
    if customer == admin or not is_hostname(customer) or not is_hostname(admin):
        raise ValueError("Set distinct real lower-case customer and admin DNS hostnames.")
    email = config.get("TLS_ISSUER","")
    if not re.fullmatch(r"[^@\s]+@[^@\s]+",email) or not is_hostname(email.rsplit("@",1)[-1]):
        raise ValueError("Set TLS_ISSUER to an actual ACME contact email; internal TLS is CI-only.")
    origins = config.get("PUBLIC_CORS_ORIGINS","").split(",")
    if set(origins) != {"https://"+customer,"https://"+admin} or len(origins) != 2:
        raise ValueError("PUBLIC_CORS_ORIGINS must list exactly the two HTTPS origins, no paths.")
    ranges = config.get("ADMIN_ALLOWED_CIDRS","").split()
    if not ranges:
        raise ValueError("Set at least one explicitly trusted admin IP or CIDR.")
    for value in ranges:
        try:
            network = ipaddress.ip_network(value, strict=False)
        except ValueError:
            raise ValueError("Invalid admin IP/CIDR; do not use wildcard or private_ranges shortcuts.") from None
        if network.prefixlen < (16 if network.version == 4 else 48):
            raise ValueError("Admin CIDR is too broad; use a narrower trusted IP/VPN range.")
    try:
        bind = ipaddress.IPv4Address(config.get("PUBLIC_BIND_ADDRESS",""))
    except ValueError:
        raise ValueError("Set an explicit IPv4 public bind address.") from None
    if bind.is_loopback or config.get("PUBLIC_HTTP_PORT","80") != "80" or config.get("PUBLIC_HTTPS_PORT","443") != "443":
        raise ValueError("Public deployment requires a non-loopback IPv4 binding on standard ports 80 and 443.")
    return customer,admin

def check_compose(path,config):
    result = subprocess.run(["docker","compose","--env-file",str(path),"-f","compose.yaml",
                "-f","compose.public.yaml","config","--format","json"],
                cwd=ROOT,capture_output=True,text=True)
    if result.returncode:
        raise ValueError("Compose configuration failed; check installed Compose version and env file.")
    services=json.loads(result.stdout)["services"]
    if any(services[n].get("ports") for n in ("db","backend","gateway")):
        raise ValueError("Public configuration MUST NOT publish DB, backend or gateway ports.")
    expected = {
        "backend":{"JWT_SECRET":config["JWT_SECRET"],"DATABASE_PASSWORD":config["MYSQL_PASSWORD"],
                   "JPA_DDL_AUTO":"validate","APP_ADMIN_REQUIRED_HOST":config["ADMIN_DOMAIN"],
                   "CORS_ALLOWED_ORIGINS":config["PUBLIC_CORS_ORIGINS"]},
        "db":{"MYSQL_PASSWORD":config["MYSQL_PASSWORD"],"MYSQL_ROOT_PASSWORD":config["MYSQL_ROOT_PASSWORD"]},
        "tls":{k:config[k] for k in ("CUSTOMER_DOMAIN","ADMIN_DOMAIN","TLS_ISSUER","ADMIN_ALLOWED_CIDRS")}
    }
    for service, values in expected.items():
        if any(services[service]["environment"].get(k)!=v for k,v in values.items()):
            raise ValueError("Rendered Compose differs from validated env; unset conflicting shell overrides.")
    ports=services["tls"].get("ports",[])
    if {(str(p["target"]),str(p["published"]),p.get("host_ip","0.0.0.0")) for p in ports} != {
        ("80","80",config["PUBLIC_BIND_ADDRESS"]),("443","443",config["PUBLIC_BIND_ADDRESS"])}:
        raise ValueError("Unexpected public TLS port mappings.")

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("env_file",type=Path)
    parser.add_argument("--check-compose",action="store_true")
    args=parser.parse_args()
    try:
        path=args.env_file.resolve()
        config=read_env(args.env_file)
        customer,admin=validate(config)
        if args.check_compose:
            check_compose(path,config)
        print("PASS: public deployment settings validated for",customer,"and",admin)
        print("DNS, certificate issuance, hosting and firewall still require operator verification.")
    except (ValueError,OSError,KeyError) as e:
        raise SystemExit(str(e)) from None

if __name__=="__main__":
    main()
