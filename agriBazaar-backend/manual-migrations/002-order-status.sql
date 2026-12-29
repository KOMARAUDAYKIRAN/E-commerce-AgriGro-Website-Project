-- Apply once, after 001-order-lines.sql. Back up first; MySQL DDL commits implicitly.
ALTER TABLE orders
    ADD COLUMN fulfillment_status VARCHAR(16) NOT NULL DEFAULT 'UNKNOWN',
    ADD COLUMN status_updated_at DATETIME(6) NULL;

-- Checkout introduced in migration 001 created known unpaid/pending orders.
-- Older orders without snapshots remain UNKNOWN (never falsely marked delivered).
UPDATE orders o
SET o.fulfillment_status = 'PENDING', o.status_updated_at = o.order_date
WHERE o.fulfillment_status = 'UNKNOWN'
  AND EXISTS (SELECT 1 FROM order_lines l WHERE l.order_id = o.id);
