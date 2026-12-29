# Deployment readiness and operations

For the optional TLS/public overlay and recovery procedures, see [PUBLIC_LAUNCH.md](PUBLIC_LAUNCH.md). The default Compose setup remains a **local/staging deployment candidate**, not a production launch. The Compose package builds the Java API, static customer pages and React admin interface, initializes an empty MySQL 8.4 database with an explicit SQL baseline, and runs the API with Hibernate **validate**. MySQL and uploaded images persist in named volumes. Only the gateway's two loopback ports are published.

## New installation

1. Install Docker/Compose v2 and copy `.env.example` to `.env`. Generate three independent strong secrets via `openssl rand -hex 32`, then set `JWT_SECRET`, `MYSQL_PASSWORD` and `MYSQL_ROOT_PASSWORD`. Never commit .env; rotate historically committed or shared credentials before use. The API fails startup for a missing/short JWT secret or token lifetime outside 1 minute–24 hours.
2. Run `docker compose up --build -d`; wait for `curl http://127.0.0.1:8080/api/health` to return `{"status":"UP"}`. The DB baseline runs only on a brand-new MySQL volume, with no sample accounts.
3. Customer: http://127.0.0.1:8080. Admin: http://127.0.0.1:8081. Each frontend uses its own gateway origin for /api and /uploads, rather than exposing the API port.
4. Sign up through the customer page using a password of at least 12 characters and at most 72 UTF-8 bytes. Public signup always assigns BUYER. For first administrator provisioning, an authorized database operator should verify the exact newly created account ID and username/email with the intended owner, then promote **only that account** in MySQL (within a transaction):
   ```sql
   SELECT id, username, email, role, blocked FROM users WHERE id = <verified_numeric_id> FOR UPDATE;
   UPDATE users SET role = 'ADMIN', auth_version = auth_version + 1
     WHERE id = <verified_numeric_id> AND role = 'BUYER' AND blocked = b'0';
   ```
   Begin a transaction before the SELECT, verify exactly one intended account/one affected row, then commit or roll back. Use the database console privately and sign out and back in afterward; never publish credentials or create a default admin. The admin interface can then provision FARMER and BUYER accounts. Protect admin access separately.
5. Stop with `docker compose down` (volumes stay). Never use `down -v` on valuable data.

## Database upgrades and files

- **Existing database:** take a backup, restore to staging, apply only missing `001`–`003` migrations per [manual migrations](agriBazaar-backend/manual-migrations/README.md); never run 000 against existing data. Resolve duplicate usernames as documented. Use `JPA_DDL_AUTO=validate`; never use create, create-drop or update against production.
- **Fresh database outside Compose:** apply `000-fresh-schema.sql` once to an empty MySQL database, then validate. It includes the previous migrations.
- Before moving an installation, back up both the database and uploaded images; verify restoration in an isolated staging environment. Preserve the previous server timezone for existing auction timestamps (fresh Compose uses Asia/Kolkata).
- Configure a persistent `UPLOAD_DIR`. Copy only audited, genuine PNG/JPEG legacy images with safe filenames; uploads are otherwise decoded/re-encoded by the API. The download handler rejects non-raster file extensions.
- Historical plaintext example accounts or credential material may exist in old deployments or Git history. Do not reuse them. Reset or disable affected accounts using an authorized recovery process, rotate secrets and review history separately.

## Deployment security and launch checklist

- The Compose ports are loopback-only HTTP. **Do not expose them directly to the Internet.** Use the optional reviewed public overlay or set up an external TLS reverse proxy/managed ingress with valid certificates; use separate customer and admin hostnames, port 8080 and 8081 as their upstreams, and HTTPS-only access. Add HSTS at the TLS layer only after correct HTTPS configuration. Restrict admin ingress via trusted access controls when feasible.
- Set `CORS_ALLOWED_ORIGINS` to exact actual HTTP(S) origins (no paths, no wildcards). Customer static configuration supports a trusted explicit `window.AGRIGRO_API_BASE_URL` before `js/api-config.js`; deployed default is same origin. Standalone React builds set `REACT_APP_API_BASE_URL`; the gateway build uses `/api`.
- Gateway auth request limit uses the socket peer (10 requests/minute with a burst of 10). If placed behind a TLS proxy, the peer may be shared by all callers; configure trusted real-IP handling for known proxy addresses or rate limiting at the outer ingress and adjust accordingly. Never blindly trust forwarded headers. Add distributed per-account abuse controls for a public multi-instance deployment. API and DB must stay private; TLS also required for any remote DB path.
- JWT expiration, signatures, user/block status and account version are checked by the API. Local customer JWTs are still browser-local storage; admin tokens are session storage. This is not a full XSS audit, MFA, account recovery, email verification, or a comprehensive security assessment. Review third-party client assets and dependency/image advisories, upgrade supported packages and pin release image digests before public launch.
- For production, use protected secrets management and a least-privilege runtime DB user; periodically test backup/restore, monitoring, alerts and log retention. Compose's database user is suitable for initial local staging but should not be the production administrative user.
- Configure SMTP via `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`. Actual provider delivery is not verified here. Orders, preorders and auctions collect no money; do not represent them as paid. Taxes, refunds, and shipping integration remain out of scope.
- The real Chromium browser workflow exercises separate buyer/farmer/admin contexts, mobile viewport navigation, products, uploads, checkout, fulfillment, reservations, auction settlement and session revocation. Inspect the current run before merging. Repeat these checks in deployed staging across devices and test checkout races, accessibility, browser compatibility and actual TLS/SMTP configuration. Test backups, TLS, monitoring and operational rollback before opening access.

## Verification

The `browser-e2e.yml` workflow installs Playwright Chromium and boots a separate empty Compose stack before running `deploy/browser-e2e.py`. It is intentionally restricted to the isolated `agrigrobrowserci` project and checks the database is empty. It provisions its own first admin and shortens only its fixture auction in the private database so the real closing scheduler can run. This is not a live-data test. SMTP is pointed at an unavailable loopback test endpoint; real email delivery is not exercised. External CDN/image requests are blocked in the test to keep core marketplace journeys deterministic; confirm those resources in deployed staging.

Backend unit/integration test workflow uses real MySQL and Java 21. Frontend workflow checks JS and tests API/view utilities and compiles the React admin build. The deployment workflow builds both images, bootstraps a clean MySQL volume, verifies Hibernate schema validation and uses `deploy/smoke-test.py` to exercise actual HTTP routes through both gateways. It covers database readiness, non-publishing of JSP/test sources, buyer signup/login, rejection of signup role spoofing, admin authorization, unpaid buyer order history, and throttling. Inspect Actions for the current run's outcome.

For a *disposable* fresh staging environment only:
```sh
python3 deploy/smoke-test.py
```
The smoke test intentionally creates one test buyer and sends invalid login attempts to exercise throttling. Do not run it against a live user environment.

For local development without Compose, use the configured env vars, fresh baseline/required migrations, Java 21 and Node 22. From backend run `mvn verify`; from admin run `npm ci && npm run build`; from repository root run `node --test agriBazzar-frontend/tests/*.test.cjs`. Set the API base for nonstandard local ports. The legacy root `target/` generated classes are not the source of truth.
