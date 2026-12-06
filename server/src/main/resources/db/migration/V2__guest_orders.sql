ALTER TABLE products ADD COLUMN stock INTEGER NOT NULL DEFAULT 0 CHECK (stock >= 0);
CREATE TABLE guest_orders (
 id UUID PRIMARY KEY,
 request_key UUID NOT NULL UNIQUE,
 fingerprint TEXT NOT NULL,
 total NUMERIC(19,2) NOT NULL CHECK (total >= 0),
 created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE guest_order_lines (
 order_id UUID NOT NULL REFERENCES guest_orders(id),
 product_id BIGINT NOT NULL REFERENCES products(id),
 name VARCHAR(160) NOT NULL,
 unit_price NUMERIC(19,2) NOT NULL,
 quantity INTEGER NOT NULL CHECK (quantity > 0),
 subtotal NUMERIC(19,2) NOT NULL,
 PRIMARY KEY (order_id, product_id)
);
