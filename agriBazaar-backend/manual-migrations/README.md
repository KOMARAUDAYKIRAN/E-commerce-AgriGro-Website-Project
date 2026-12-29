# Quantity-aware checkout migration

Before deploying this version to an existing MySQL database, back up the database
and apply `001-order-lines.sql` to the same database used by the backend.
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
with quantity one. No payment gateway or fulfillment status update is implemented.
