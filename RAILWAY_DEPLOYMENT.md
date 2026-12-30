# Railway staging deployment

This optional Railway configuration preserves the Compose deployment and creates three separate services using the repository root as build context.

| Service | Dockerfile | Network / storage |
|---|---|---|
| mysql | deploy/railway/mysql.Dockerfile | Private TCP 3306, persistent /var/lib/mysql |
| backend | deploy/railway/backend.Dockerfile | Private TCP 8083, persistent /var/lib/agrigro |
| gateway | deploy/railway/gateway.Dockerfile | Public HTTPS to customer 8080; private admin 8081 |

Use the service names `mysql`, `backend`, and `gateway`. The gateway connects to backend.railway.internal; the Java service connects to mysql.railway.internal. Configure private network endpoints with these names if provider-generated names differ. Do not expose the database or backend through a public domain/TCP proxy.

Fresh installations only: the MySQL image runs the reviewed baseline SQL once, on an empty volume. Existing data requires the migration/backup runbook. Set MYSQL_DATABASE=agribazaar, MYSQL_USER=agribazaar, and independent random MYSQL_PASSWORD and MYSQL_ROOT_PASSWORD. Configure backend DATABASE_URL=jdbc:mysql://mysql.railway.internal:3306/agribazaar, DATABASE_USERNAME, DATABASE_PASSWORD, JWT_SECRET, JPA_DDL_AUTO=validate, UPLOAD_DIR=/var/lib/agrigro/uploads, PORT=8083, CORS_ALLOWED_ORIGINS (exact public HTTPS shop origin), APP_ADMIN_REQUIRED_HOST (a reserved private admin hostname), TZ=Asia/Kolkata. Java drops privileges after preparing the upload directory on the mounted volume. Configure gateway CUSTOMER_HOST and ADMIN_HOST to the exact respective hostnames (do not include scheme or port). Attach the generated HTTPS domain only to port 8080. Use /api/health as the backend and gateway readiness check.

The admin listener on 8081 remains private: set ADMIN_HOST and APP_ADMIN_REQUIRED_HOST to the same reserved hostname and arrange a separately reviewed trusted access path, first-admin provisioning and host restrictions before exposing it. The public customer gateway overwrites the upstream host, so ADMIN tokens/sign-ins cannot use the customer API. Do not create a public admin domain without an appropriate ingress/security design. Gateway rate limiting is shared by direct edge-proxy peers until trusted-client handling is reviewed.

Railway services and persistent volumes can incur recurring resource costs. Review plan limits, billing caps and backup availability. Configure monitoring and backups separately; the local Compose backup utility is not a Railway volume backup. Verify public HTTPS, database readiness, auth and catalog in a disposable staging workflow. Payments, SMTP delivery, admin ingress and production-grade operational controls are not implied by a public customer URL.


## Optional demo inventory

Only on an isolated demo with a single backend replica and an empty catalog, set AGRIGRO_DEMO_CATALOG=true on the backend for one startup. Verify eight [Demo] products at /api/products, then unset the flag. The transactional initializer skips non-empty catalogs and never creates users. Samples have illustrative INR prices and stock, with no shipping or money collection. Remove all samples before enabling real sales. The flag defaults to off.
