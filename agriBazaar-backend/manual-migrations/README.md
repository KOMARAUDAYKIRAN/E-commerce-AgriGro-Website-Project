# Checkout and order management migrations

Before deploying this version to an existing MySQL database, back up the database
and apply unapplied migrations in order to the same database used by the backend:

1. `001-order-lines.sql` (order snapshot table)
2. `002-order-status.sql` (persistent fulfillment status and last update time)

Apply each only once; migration 002 alters the existing orders table.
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
