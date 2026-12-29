# Deployment readiness and security audit

This branch is a **review candidate, not a production release**.

## Changes in this branch
- Removed the committed JWT signing secret; set `JWT_SECRET` to a fresh random value (32+ bytes) in your host's secret manager. **Rotate the previously committed secret**.
- Configured database, mail, uploads, server port, and allowed CORS origins through environment variables.
- Restricted generic `/api/**` access to authenticated callers and enabled Spring Security CORS processing.

## Required environment variables
```env
JWT_SECRET=replace-with-unique-random-secret-at-least-32-bytes
DATABASE_URL=jdbc:mysql://db-host:3306/agribazaar
DATABASE_USERNAME=agribazaar
DATABASE_PASSWORD=replace-me
CORS_ALLOWED_ORIGINS=https://your-frontend.example
PORT=8083
JPA_DDL_AUTO=validate
```

## Blockers before public deployment
1. **Authorization**: CartController, CartItemController, order, product, user and admin routes require object-level ownership checks and role authorization. Authentication alone does not solve insecure direct object references.
2. **JWT**: Verify user lookup, expiration and invalid-token handling; ensure issued tokens have appropriate expiry and log safely without logging tokens.
3. **Frontend**: Replace all `localhost:8083` API calls with a centralized, configurable HTTPS API base URL and attach authorization where needed.
4. **CORS**: Verify actual deployment domains and all API routes. Avoid wildcard origins.
5. **Database**: Introduce Flyway/Liquibase migrations and provision the production schema. Do not rely on Hibernate `update` in production.
6. **Build**: Run Java 21 Maven tests and production packaging, frontend lint/browser tests, and admin dashboard build.
7. **Product**: Validate catalog, signup/login, cart, checkout, orders, upload handling and admin workflows end-to-end with separate user accounts.
8. **Security**: Check dependency advisories, XSS from HTML interpolation, rate limiting, payment handling and secret history. A committed secret remains in Git history even after deletion.
9. **Content/UI**: Test mobile navigation, forms, accessibility, image loading, loading/empty/error states, product descriptions and responsive layouts.

## Local validation
```bash
cd agriBazaar-backend
./mvnw test
./mvnw package
cd ../admin-dashboard
npm ci
npm run build
```

**Warning:** This branch may require frontend/API adjustments before existing flows work. Do not merge or deploy without passing the checks above.
