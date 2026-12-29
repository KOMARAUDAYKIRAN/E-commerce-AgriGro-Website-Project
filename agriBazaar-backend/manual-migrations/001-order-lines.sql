-- Apply once to the existing MySQL database before deploying this version.
-- Existing order_products records are preserved; historical price snapshots cannot be reconstructed.
CREATE TABLE IF NOT EXISTS order_lines (
    order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,
    product_name VARCHAR(255) NOT NULL,
    quantity INT NOT NULL,
    unit_price DECIMAL(19,2) NOT NULL,
    PRIMARY KEY (order_id, product_id),
    CONSTRAINT fk_order_lines_order FOREIGN KEY (order_id) REFERENCES orders(id)
) ENGINE=InnoDB;
