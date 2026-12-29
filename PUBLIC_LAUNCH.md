# Public launch runbook

The public overlay is a deployment **candidate**, not a deployed public service. It is a single-host architecture for a Linux VPS or equivalent Docker host that you control. No paid service, domain, certificate or payment gateway is provisioned by the repository.

## Architecture

```
Internet → Caddy :80/:443 (automatic HTTPS)
                ├─ customer hostname → private nginx customer :8080
                └─ IP-restricted admin hostname → private nginx admin :8081
                                      → private Spring Boot :8083 → private MySQL :3306
```

The overlay removes gateway port mappings. The database and API are not published to the host, and only Caddy exposes ports 80 and 443. Caddy uses explicit TLS hostnames, redirects HTTP to HTTPS, and sets an initial five-minute HSTS policy. The admin hostname allows only specified direct client IPs/CIDRs. The backend also requires the admin hostname for ADMIN sign-ins and JWT authentication; merely knowing an admin token on the customer hostname is not sufficient. It still enforces existing object and role-level authorization. Keep the backend and plain HTTP gateway private; this additional host check relies on the ingress overwriting the upstream Host header.

A dedicated Docker ingress network (172.31.246.0/28) assigns Caddy 172.31.246.2 and nginx 172.31.246.3; nginx trusts **only** that IP and the overwritten X-AgriGro-Client-IP header. Do not attach untrusted containers to this network. If it conflicts with an existing network, change the subnet and both static IPs together with the exact trusted IP in `deploy/public-real-ip.conf`. The admin IP list and rate limiter use the direct peer. Do not put an unconfigured CDN, load balancer or proxy in front: the apparent peer can be shared, and admin access may fail or be too broad. An external proxy requires a separately reviewed trusted-proxy design.

## 1. Prepare server and domain

- Choose a Linux host with Docker Engine and Compose v2.24+ (needed for Compose overlay port reset), Git and Python 3.12+. Capacity depends on traffic; test memory, disk and CPU for Java, MySQL and builds. Use an approved VPS/cloud budget; no provider or service is purchased automatically.
- Create two verified DNS records, e.g. shop.your-domain and admin.your-domain. Point A records to the server's public IPv4 address; publish AAAA only when IPv6 ingress is properly configured. Verify both records, correct public routing and unrestricted ACME challenge connectivity to 80/443.
- Enable host/provider firewall, limit SSH to your authorized access network and use SSH keys. Permit 80/443 only as needed; do not expose 3306, 8083, 8080 or 8081. Restrict admin hostname with the actual trusted remote IP/VPN egress range. Ensure out-of-band SSH access before changing firewall rules. Docker networking can interact with host firewall rules; verify exposure from an external machine.
- Confirm you control the email address used for the ACME contact. Review dependency/image advisories and pin the deployed image digests for repeatable releases. The example uses major-version image tags, not a reproducible digest lock.

## 2. Configure secrets and validate

```sh
git clone https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project.git
cd E-commerce-AgriGro-Website-Project
cp .env.public.example .env.public
chmod 600 .env.public
# Generate each value separately, then enter it into the private file:
openssl rand -hex 32
# Repeat twice more for the database user and database root password.
# Edit .env.public: real CUSTOMER_DOMAIN, ADMIN_DOMAIN, TLS_ISSUER email,
# literal ADMIN_ALLOWED_CIDRS, exact PUBLIC_CORS_ORIGINS, and separate secrets.
python3 deploy/public-preflight.py .env.public --check-compose
```

Use distinct real hostnames, exact HTTPS origins, and one or more narrow trusted IPs/CIDRs separated by spaces. Never use a world-wide mask, wildcard, or `internal` TLS issuer in a public deployment. The preflight validates config and rendered Compose port/host/secret settings without printing secrets; DNS, certificates and actual firewall reachability are still manual checks. Avoid conflicting shell environment overrides. Store credentials in protected host secret management; never commit or share the file. Rotate any historically exposed credentials.

For a **fresh database**, the baseline initializes once on a new volume. To migrate an existing installation, back up, restore into staging, and follow the migration guide for unapplied upgrades. Never reinitialize or attach an existing dataset without verifying schema and role/credential state.

## 3. Start the public candidate

Use one explicit project name consistently (for example, agrigro-live). Run the command below only on the authorized server once the preceding steps pass.

```sh
docker compose -p agrigro-live --env-file .env.public -f compose.yaml -f compose.public.yaml up --build -d
docker compose -p agrigro-live --env-file .env.public -f compose.yaml -f compose.public.yaml ps
docker compose -p agrigro-live --env-file .env.public -f compose.yaml -f compose.public.yaml logs --tail=100 tls backend
```

Do not publish the staging gateway ports or use a second local stack on the public host. Caddy manages domain certificates automatically when validation succeeds; the `tls_data` volume preserves its certificate and ACME material. Verify both HTTPS origins with ordinary browser trust (no bypass). Test HTTP redirect, customer readiness `/api/health`, customer signup/login, and admin access from an authorized network and an unauthorized one. Verify hostname and certificate chain. Increase HSTS lifetime only after confirming the domains work reliably. The dedicated admin hostname is not meant for search indexing.

Provision the first admin via verified buyer registration and the private database console, following [deployment readiness](DEPLOYMENT_READINESS.md). Sign in from the allowlisted admin network at the admin hostname. Use admin management for farmer accounts. Public customer login does not accept ADMIN credentials when the public overlay is enabled.

## 4. Data backup and tested recovery

Stop writes before backup. Schedule a maintenance window; the following deliberately stops public ingress, gateway and backend (DB remains running). Do **not** execute on a live service without an approved maintenance window. The backup utility will not stop or restart anything by itself.

```sh
docker compose -p agrigro-live --env-file .env.public -f compose.yaml -f compose.public.yaml stop tls gateway backend
python3 deploy/data-ops.py --project agrigro-live --env-file .env.public backup /protected/agrigro-backups
docker compose -p agrigro-live --env-file .env.public -f compose.yaml -f compose.public.yaml up -d
```

The private timestamped backup contains a compressed logical MySQL dump, raster upload archive and SHA-256 manifest with row/file counts. Keep the directory outside the repository, encrypt off-host copies, limit access, set retention according to your needs, and regularly run a recovery exercise. SHA-256 detects corruption but does not authenticate an untrusted backup; restore only operator-controlled backups. This does not back up deployment secrets, TLS private keys, logs or infrastructure config. Securely manage those separately; Caddy can reissue certificates if DNS and rate limits permit.

Recovery is **not** an in-place destructive restore. Use a separate protected env file with new independently generated secrets, and a unique project name beginning with `agrigro-restore-`. Ensure the host has enough resources. On an isolated staging host, start only the fresh MySQL and build the backend image:

```sh
docker compose -p agrigro-restore-drill --env-file .env.restore -f compose.yaml up -d --wait db
docker compose -p agrigro-restore-drill --env-file .env.restore -f compose.yaml build backend
python3 deploy/data-ops.py --project agrigro-restore-drill --env-file .env.restore restore /protected/agrigro-backups/agrigro-backup-TIMESTAMP-ID --confirm-empty-project agrigro-restore-drill
docker compose -p agrigro-restore-drill --env-file .env.restore -f compose.yaml up -d --build
```

Use a valid backup directory path instead of the timestamp placeholder. The restore helper verifies checksums and archive safety, requires an empty database and uploads directory, rejects existing backend containers and verifies restored counts. If interrupted, discard only the disposable target and retry from a verified backup, not the original live project. Verify database health, new login with the restored account (old JWTs must be invalid due to new signing secret), order history and actual images. Only then plan a controlled migration/cutover with preserved data. Never run `down -v` on the source or any valuable project.

## 5. Launch decision and handover

Before enabling public traffic, the owner must confirm:

- [ ] Provider/server, domain names, approved budget and admin IP range.
- [ ] DNS, public-trusted HTTPS, firewall exposure, real admin access and outside-network denial.
- [ ] Staging smoke/browser checks and restore drill green on the exact release revision; actual hosted desktop/mobile/browser checks.
- [ ] Unique credentials, first administrator, role permissions and secure secret storage, least-privilege DB runtime credentials, operating system and dependency security review.
- [ ] Monitoring and alerting for readiness, certificate renewal, disk usage, failed requests, resource limits and backups; incident/rollback procedure assigned to a maintainer.
- [ ] Content review: only accurate listings, sample/illustrative pages clearly identified, contact/support, appropriate privacy and terms reviewed for the intended audience.
- [ ] SMTP provider configured and real delivery tested if notifications are advertised.
- [ ] Orders explicitly unpaid; auction/reservation flows do not collect payments; no payment or refund service has been implemented. Do not market payment collection or take real orders before the operational model is approved.

Rollback must not overwrite newer live data. Record the release commit/image digests and test a previous compatible image against staging before rolling back. For schema changes, use reviewed migrations and backups; restore a separate stack with approved data-loss/cutover decisions. Do not use destructive database reset commands.

## Automated verification

The public-launch workflow builds an isolated loopback-only Compose TLS stack, using Caddy's internal CA solely for CI. It verifies the certificate against that CA (not an insecure TLS bypass), both hostnames, redirects, private ports, authorized and denied admin ingress, admin token isolation, spoof-resistant throttling, real raster upload, quiesced backup and isolated restore. It then checks restored application health, authentication, catalog data, and the exact uploaded file bytes. This does not obtain a publicly trusted certificate or deploy to a real domain. Review Actions on the exact revision.

Reference documentation: [Caddy TLS](https://caddyserver.com/docs/caddyfile/directives/tls), [Caddy reverse proxy](https://caddyserver.com/docs/caddyfile/directives/reverse_proxy), [Caddy request matchers](https://caddyserver.com/docs/caddyfile/matchers), [Compose overlay merge/reset](https://docs.docker.com/reference/compose-file/merge).
