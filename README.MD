# AgriBazaar / AgriGro

An open-source agricultural marketplace built with Java 21, Spring Boot, MySQL, plain HTML/CSS/JavaScript and a React administration dashboard.

[![Backend build and tests](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/backend-build.yml/badge.svg)](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/backend-build.yml)
[![Frontend checks](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/order-frontend.yml/badge.svg)](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/order-frontend.yml)
[![Deployment smoke test](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/deployment-smoke.yml/badge.svg)](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/deployment-smoke.yml)

[![Browser journeys](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/browser-e2e.yml/badge.svg)](https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project/actions/workflows/browser-e2e.yml)

## What works

- Public product catalog; buyer registration and JWT login.
- Authenticated cart, transactional checkout, order history and fulfillment tracking.
- Admin product and account management and order fulfillment.
- Farmer-owned inventory, future-harvest reservations and auctions.
- Validated raster image uploads and recorded auction winners.

**Payments are not implemented.** Orders remain unpaid; reservations and winning bids are not paid orders. Zero-waste examples, community, agricultural news and market-price content are illustrative/independent pages, not verified live commerce or market data. No automated tax, shipping or refund integration is included.

## Start a local staging instance

Prerequisites: Docker with Compose v2.

```sh
git clone https://github.com/KOMARAUDAYKIRAN/E-commerce-AgriGro-Website-Project.git
cd E-commerce-AgriGro-Website-Project
cp .env.example .env
# Edit .env and set JWT_SECRET, MYSQL_PASSWORD and MYSQL_ROOT_PASSWORD.
# Generate each independently with: openssl rand -hex 32
docker compose up --build -d
```

- Customer marketplace: http://127.0.0.1:8080
- Administration dashboard: http://127.0.0.1:8081
- Database-backed readiness: http://127.0.0.1:8080/api/health

Allow several minutes on the first startup. Check `docker compose ps` and `docker compose logs backend` if readiness is not UP. There are no default user/admin credentials. Sign up a buyer account and follow the administrator provisioning instructions in [Deployment readiness](DEPLOYMENT_READINESS.md). The gateway binds to **loopback only**; it does not publish the database or backend port.

```sh
docker compose down
```

Do not use `down -v` unless you deliberately want to erase the database and upload volumes of a disposable instance.

## Preparing a public host

The optional public Compose overlay adds a TLS reverse proxy, private application ports, separate customer/admin hostnames, admin network and hostname restrictions, configuration preflight and backup/recovery tooling. Follow [PUBLIC_LAUNCH.md](PUBLIC_LAUNCH.md) before deploying. The repo does not create an actual VPS or domain. The local staging setup remains the default.

## Existing installations and local development

See [Deployment readiness](DEPLOYMENT_READINESS.md) for a new database, existing migrations, secrets, TLS, backups, account provisioning, smoke testing, and deployment limitations. See [manual migrations](agriBazaar-backend/manual-migrations/README.md) for schema setup. For Java/React development, use Java 21, Maven, Node 22 and MySQL 8.4. The historical Windows demo scripts and JSP pages are not the deployment path.

## Repository

- `agriBazaar-backend/`: Spring Boot REST API, JPA entities, SQL migrations, tests.
- `agriBazzar-frontend/`: customer and farmer browser application.
- `admin-dashboard/`: React administration UI.
- `deploy/`: gateway/backend images and deployment smoke test.
- `.github/workflows/`: backend, frontend and Compose checks.

See [CONTRIBUTING.md](CONTRIBUTING.md), [SECURITY.md](SECURITY.md) and [MIT License](LICENSE).

Maintainer: Uday Kiran — [GitHub](https://github.com/KOMARAUDAYKIRAN).
