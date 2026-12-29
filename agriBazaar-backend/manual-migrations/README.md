# Checkout and order management migrations

**Brand-new, empty MySQL 8.4 database:** apply `000-fresh-schema.sql` once. It already includes changes 001–003; do not apply those again. The Compose setup initializes this baseline automatically on a new volume. Existing databases must never run 000.

Before deploying this version to an existing MySQL database, back up the database
and apply unapplied migrations in order to the same database used by the backend:

1. `001-order-lines.sql` (order snapshot table)
2. `002-order-status.sql` (persistent fulfillment status and last update time)
3. `003-admin-management.sql` (account status/session version, unique username, product version)

Apply each only once. Before applying 003, run its duplicate-username precheck and resolve any conflicting accounts without deleting history. All users must sign in again after upgrading: older JWTs lack an authentication version.
The application defaults to Hibernate schema validation; it will not create this
table automatically. Fresh throwaway test databases use `JPA_DDL_AUTO=create-drop`.
Do not use create-drop on production data.

The original orders and order_products tables are unchanged. New orders also
record item quantities, product names and two-decimal unit prices in order_lines.
Legacy orders have no reliable item-level historical prices; their status and
payment status are shown as unknown.

POST /api/orders/checkout uses the authenticated buyer's server-side cart. Supply
the reviewed quantities by product ID and expected total, for example
`{"quantities":{"42":2},"expectedTotal":"150.00"}`. The backend checks these against
the locked cart and current server prices, creates an unpaid order, decrements stock
and clears the cart in one transaction. Conflicts return HTTP 409 without committing
any changes. The legacy /api/orders/place endpoint still accepts unique product IDs
with quantity one. No payment gateway is implemented.

## Order management

- GET /api/orders/me?page=0&size=20 returns only the authenticated user's orders, newest IDs first (maximum page size 50).
- GET /api/orders/{id} returns an order only to its owner or an administrator.
- GET /api/orders/admin/session verifies that a JWT belongs to an existing ADMIN account.
- PUT /api/orders/{id}/status requires an ADMIN JWT and a JSON body such as
  `{"expectedStatus":"pending","status":"processing"}`. The persisted transitions are pending → processing → shipped → delivered only. A stale or invalid transition is HTTP 409. Unknown legacy orders and delivered orders are not editable. Payment remains separate and unpaid; a fulfillment update never records payment.

Use an existing securely provisioned ADMIN account to sign in to the admin order console. Do not create public admin signup or commit account credentials.

## Admin product and user management

Product POST/PUT accept name, description, price (max two decimals), stock and optional imageUrl. PUT requires expectedVersion from the product response. DELETE requires expectedVersion as a query parameter; linked products return 409 instead of deleting order/cart data. Stock updates from checkout also advance the product version.

User admin POST/PUT use username, email, role (BUYER/FARMER), optional password on update, and expectedVersion on update. PUT /api/users/{id}/status accepts blocked and expectedVersion. Account updates and block/unblock invalidate previous JWTs. Existing ADMIN accounts cannot be changed or created via these endpoints. Permanent user deletion is intentionally disabled; blocking preserves history. No password or nested entity graph is returned by user management.

## Farmer marketplace

This release adds no schema changes. Apply migrations 001–003 if not already applied. Existing farmer roles are provisioned through admin user management, not public signup. Uploads are validated, decoded and re-encoded to PNG in UPLOAD_DIR (default under the backend user's home). Before rollout, copy only audited, genuine legacy raster images from the old working-directory uploads folder into the configured directory if their names/links need preservation; do not import arbitrary executable content. Store the directory on persistent private filesystem storage and serve only over the configured /uploads URL. Configure CORS_ALLOWED_ORIGINS for actual frontend origins. Preorders are unpaid reservations with five places per listing, no duplicate buyers, no owner self-reservations, and no withdrawal while reservations exist. Preorder mail is best-effort after commit; SMTP credentials and delivery are deployment concerns. Auction owners must be farmers, bids use row locks, first bid must meet starting price and later bids must exceed the highest actual bid. Auction closing uses existing server-local timestamps; retain the same server timezone across deployment. Auction wins and preorder reservations do not create paid orders or collect money.
