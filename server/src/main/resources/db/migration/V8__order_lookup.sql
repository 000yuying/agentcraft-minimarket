-- MINI-S028：訪客查單（可讀訂單編號、手機末三碼）與狀態歷程。
ALTER TABLE guest_orders ADD COLUMN order_no VARCHAR(20) UNIQUE;
ALTER TABLE guest_orders ADD COLUMN phone_last3 CHAR(3) CHECK (phone_last3 ~ '^[0-9]{3}$');

CREATE TABLE order_number_counters (
 day DATE PRIMARY KEY,
 last INTEGER NOT NULL
);

CREATE TABLE order_status_events (
 id BIGSERIAL PRIMARY KEY,
 order_id UUID NOT NULL REFERENCES guest_orders(id) ON DELETE CASCADE,
 status VARCHAR(16) NOT NULL CHECK (status IN ('NEW','PREPARING','COMPLETED')),
 occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX order_status_events_order ON order_status_events(order_id, occurred_at, id);

-- 既有訂單依台北時區日期補編號；歷史狀態時間未知，只補「成立」事件。
WITH numbered AS (
 SELECT id, (created_at AT TIME ZONE 'Asia/Taipei')::date AS day,
        row_number() OVER (PARTITION BY (created_at AT TIME ZONE 'Asia/Taipei')::date ORDER BY created_at, id) AS n
 FROM guest_orders
)
UPDATE guest_orders o SET order_no = 'MM-' || to_char(numbered.day, 'YYYYMMDD') || '-' ||
  CASE WHEN numbered.n < 1000 THEN lpad(numbered.n::text, 3, '0') ELSE numbered.n::text END
FROM numbered WHERE o.id = numbered.id;
INSERT INTO order_number_counters(day, last)
 SELECT (created_at AT TIME ZONE 'Asia/Taipei')::date, count(*) FROM guest_orders GROUP BY 1;
INSERT INTO order_status_events(order_id, status, occurred_at) SELECT id, 'NEW', created_at FROM guest_orders;
ALTER TABLE guest_orders ALTER COLUMN order_no SET NOT NULL;

CREATE FUNCTION guest_orders_before_insert() RETURNS trigger AS $$
DECLARE
 d DATE := (COALESCE(NEW.created_at, CURRENT_TIMESTAMP) AT TIME ZONE 'Asia/Taipei')::date;
 seq INTEGER;
BEGIN
 INSERT INTO order_number_counters(day, last) VALUES (d, 1)
  ON CONFLICT (day) DO UPDATE SET last = order_number_counters.last + 1
  RETURNING last INTO seq;
 NEW.order_no := 'MM-' || to_char(d, 'YYYYMMDD') || '-' ||
  CASE WHEN seq < 1000 THEN lpad(seq::text, 3, '0') ELSE seq::text END;
 RETURN NEW;
END $$ LANGUAGE plpgsql;
CREATE TRIGGER guest_orders_number BEFORE INSERT ON guest_orders
 FOR EACH ROW EXECUTE FUNCTION guest_orders_before_insert();

CREATE FUNCTION guest_orders_record_status() RETURNS trigger AS $$
BEGIN
 IF TG_OP = 'INSERT' OR NEW.status IS DISTINCT FROM OLD.status THEN
  INSERT INTO order_status_events(order_id, status) VALUES (NEW.id, NEW.status);
 END IF;
 RETURN NULL;
END $$ LANGUAGE plpgsql;
CREATE TRIGGER guest_orders_status_history AFTER INSERT OR UPDATE OF status ON guest_orders
 FOR EACH ROW EXECUTE FUNCTION guest_orders_record_status();
