-- Baseline for an EMPTY MySQL 8.4 database only. No credentials or sample data.
-- Existing instances must use unapplied upgrades 001-003 instead.
CREATE TABLE users (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 username VARCHAR(255) NOT NULL UNIQUE, email VARCHAR(255) UNIQUE,
 password VARCHAR(255) NOT NULL, role VARCHAR(255), blocked BIT NOT NULL DEFAULT b'0',
 auth_version BIGINT NOT NULL DEFAULT 0
) ENGINE=InnoDB;
CREATE TABLE product (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
 version BIGINT NOT NULL DEFAULT 0, name VARCHAR(255), description VARCHAR(255),
 price DOUBLE NOT NULL, stock INT NOT NULL, expected_price DOUBLE,
 expected_harvest_date DATE, upload_time DATETIME(6), image_url VARCHAR(255),
 farmer_id BIGINT, FOREIGN KEY (farmer_id) REFERENCES users(id)
) ENGINE=InnoDB;
CREATE TABLE cart (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, user_id BIGINT UNIQUE,
 FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB;
CREATE TABLE cart_item (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, quantity INT NOT NULL, price DOUBLE NOT NULL,
 cart_id BIGINT, product_id BIGINT,
 FOREIGN KEY (cart_id) REFERENCES cart(id), FOREIGN KEY (product_id) REFERENCES product(id)
) ENGINE=InnoDB;
CREATE TABLE orders (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, order_date DATETIME(6), total_amount DOUBLE NOT NULL,
 fulfillment_status VARCHAR(16) NOT NULL DEFAULT 'UNKNOWN', status_updated_at DATETIME(6),
 user_id BIGINT, FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB;
CREATE TABLE order_products (
 order_id BIGINT NOT NULL, product_id BIGINT NOT NULL,
 FOREIGN KEY (order_id) REFERENCES orders(id), FOREIGN KEY (product_id) REFERENCES product(id)
) ENGINE=InnoDB;
CREATE TABLE order_lines (
 order_id BIGINT NOT NULL, product_id BIGINT NOT NULL, product_name VARCHAR(255) NOT NULL,
 quantity INT NOT NULL, unit_price DECIMAL(19,2) NOT NULL, PRIMARY KEY(order_id,product_id),
 FOREIGN KEY (order_id) REFERENCES orders(id)
) ENGINE=InnoDB;
CREATE TABLE pre_order (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, product_id BIGINT, buyer_id BIGINT,
 buyer_email VARCHAR(255), created_at DATETIME(6),
 FOREIGN KEY (product_id) REFERENCES product(id), FOREIGN KEY (buyer_id) REFERENCES users(id)
) ENGINE=InnoDB;
CREATE TABLE auction (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, status VARCHAR(255), title VARCHAR(255),
 starting_price DOUBLE NOT NULL, highest_bid DOUBLE NOT NULL, highest_bidder VARCHAR(255),
 start_time DATETIME(6), end_time DATETIME(6), image_url VARCHAR(255), owner_id BIGINT, winner_id BIGINT,
 FOREIGN KEY (owner_id) REFERENCES users(id), FOREIGN KEY (winner_id) REFERENCES users(id)
) ENGINE=InnoDB;
CREATE TABLE bid (
 id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY, bid_amount DOUBLE NOT NULL, highest_bid DOUBLE NOT NULL,
 bid_time DATETIME(6), auction_id BIGINT, user_id BIGINT,
 FOREIGN KEY (auction_id) REFERENCES auction(id), FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB;
