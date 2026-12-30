# AgriGro (AgriBazaar)

An open-source agricultural marketplace connecting buyers with farmers through a product catalog, inventory management, future-harvest reservations and auctions. Built with Java 21, Spring Boot, MySQL, HTML/CSS/JavaScript and a React administration dashboard.

[![Backend build and tests](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/backend-build.yml/badge.svg)](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/backend-build.yml)
[![Frontend checks](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/order-frontend.yml/badge.svg)](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/order-frontend.yml)
[![Deployment smoke test](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/deployment-smoke.yml/badge.svg)](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/deployment-smoke.yml)
[![Browser journeys](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/browser-e2e.yml/badge.svg)](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/browser-e2e.yml)
[![Public HTTPS and recovery drill](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/public-launch.yml/badge.svg)](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/public-launch.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

**Deployment status:** [live Railway marketplace](https://gateway-production-c1e0e57f.up.railway.app/) — public staging website with Spring Boot API, persistent MySQL database and image storage. [Health endpoint](https://gateway-production-c1e0e57f.up.railway.app/api/health) verifies database-backed readiness. The administration listener remains private; payment processing, live SMTP and production monitoring are not implemented or verified.

The [live project showcase](https://komaraudaykiran.github.io/E-commerce-AgriGro-Website-Project/) is a static project overview on GitHub Pages. It does not connect to the marketplace API or provide a working checkout.

## Features

| Role | Supported capabilities |
| --- | --- |
| Buyer | Register and sign in, browse/search the product catalog, manage an authenticated cart, submit an unpaid order, view fulfillment status, reserve future harvests and bid in auctions. |
| Farmer | Manage owned inventory, upload validated raster images, publish future-harvest listings and create auctions. |
| Administrator | Manage products and accounts, provision farmer accounts, block/unblock users, and advance order fulfillment. |

**Scope:** payments are not implemented. Orders remain unpaid; reservations and winning bids are not paid orders. Zero-waste examples, community, agricultural news and market-price pages are illustrative or independent, not verified live commerce or market data. Tax, shipping/refund integration, verified external SMTP and other production controls remain pending.

## Architecture

```text
Customer / farmer browser          Admin React dashboard
             │                              │
             └────────── Nginx gateway ──────┘
                            │
                    Spring Boot REST API
                     │                │
                 MySQL 8.4      Persistent uploads
```

The default Compose stack publishes only loopback gateway ports. An optional public deployment overlay adds Caddy TLS, separate customer/admin hostnames and restricted admin ingress. The API and database remain private.

## Quick start — local staging

**Prerequisite:** Docker Engine with Compose v2.24+, Git and OpenSSL to generate secrets.

```sh
git clone https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project.git
cd E-commerce-AgriGro-Website-Project
cp .env.example .env
# Generate three separate secrets using openssl rand -hex 32.
# Set JWT_SECRET, MYSQL_PASSWORD and MYSQL_ROOT_PASSWORD in .env.
docker compose up --build -d
```

| Local endpoint | Purpose |
| --- | --- |
| [http://127.0.0.1:8080](http://127.0.0.1:8080) | Customer and farmer marketplace |
| [http://127.0.0.1:8081](http://127.0.0.1:8081) | Administration dashboard |
| [http://127.0.0.1:8080/api/health](http://127.0.0.1:8080/api/health) | Database-backed readiness |

Allow time for the initial build and MySQL initialization. Use `docker compose ps` and `docker compose logs backend` for troubleshooting. There are no default account credentials. Register a buyer and follow the verified first-admin procedure in [Deployment readiness](DEPLOYMENT_READINESS.md) before provisioning farmers. Store credentials privately.

Stop the stack with `docker compose down`. Do not use `down -v` unless you deliberately intend to erase the database and upload volumes of a disposable instance.

## Test and develop

For development outside Docker, use Java 21, Maven, Node 22 and MySQL 8.4. Configure private environment variables and initialize the fresh schema or apply required migrations as documented; never reinitialize an existing database.

- Backend: from `agriBazaar-backend/`, run `mvn verify` against the configured test MySQL instance.
- Customer JavaScript: from the repository root, run `node --test agriBazzar-frontend/tests/*.test.cjs`.
- Admin: from `admin-dashboard/`, run `npm ci`, `npm test -- --watchAll=false --runInBand --testPathPattern=adminApi.test.js` and `npm run build`.
- Recovery utility guards: `python3 -m unittest discover -s deploy -p test_launch_ops.py`.

[GitHub Actions](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions) verifies builds, frontend checks, real MySQL staging, Chromium desktop/mobile workflows and isolated HTTPS/backup recovery. CI does not create a public hosting service. Browser and deployment exercises create disposable test accounts and data; never run them against a real customer database.

## Public deployment

For managed Railway staging, see [Railway deployment](RAILWAY_DEPLOYMENT.md). The admin port is private by default.

Use [PUBLIC_LAUNCH.md](PUBLIC_LAUNCH.md) to plan a public deployment on an authorized Docker host. The optional overlay includes verified-hostname TLS, private API/DB ports, admin network/hostname restrictions, configuration preflight and guarded data recovery. Hosting, DNS, real certificate validation, monitoring, security reviews and operational approval are separate launch steps. The Railway staging link above has been verified; it does not imply payment processing or a production commerce launch.

- [Deployment readiness and operational security](DEPLOYMENT_READINESS.md)
- [Database schema and migrations](agriBazaar-backend/manual-migrations/README.md)
- [Public launch and backup recovery runbook](PUBLIC_LAUNCH.md)

The historical Windows demo scripts and JSP pages are not the maintained deployment path.

## Repository structure

| Directory | Responsibility |
| --- | --- |
| `agriBazaar-backend/` | Java Spring Boot API, JPA, MySQL schema and tests |
| `agriBazzar-frontend/` | Customer and farmer web application |
| `admin-dashboard/` | React administration dashboard |
| `deploy/` | Gateway and backend images, configuration and integration/recovery scripts |
| `.github/workflows/` | CI verification |

## Contributing

Read [CONTRIBUTING.md](CONTRIBUTING.md) and the [Code of Conduct](CODE_OF_CONDUCT.md). Review [issues](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/issues) and [pull requests](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/pulls) before proposing changes. Security reports should follow [SECURITY.md](SECURITY.md), rather than being posted publicly.

Thanks to the [contributors](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/graphs/contributors) who have helped develop AgriGro.

**Maintainer:** Uday Kiran — [GitHub](https://github.com/KOMARAUDAYKIRAN).

Released under the [MIT License](LICENSE).
