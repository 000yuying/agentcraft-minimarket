-- 規格使用既有商品作為可售 SKU；價格、庫存與訂單鎖定只有 products 一份權威資料。
CREATE TABLE product_variants (
 product_id BIGINT NOT NULL REFERENCES products(id) ON DELETE CASCADE,
 sku_id BIGINT NOT NULL REFERENCES products(id) ON DELETE CASCADE,
 label VARCHAR(160) NOT NULL CHECK (length(trim(label)) > 0),
 position INTEGER NOT NULL DEFAULT 0 CHECK (position >= 0),
 PRIMARY KEY (product_id, sku_id),
 UNIQUE (product_id, label)
);
-- 不為既有商品編造包裝、價格或庫存；尚未設定規格時以原商品作為單一規格。
