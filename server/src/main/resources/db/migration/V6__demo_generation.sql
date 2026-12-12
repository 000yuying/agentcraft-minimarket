-- Session 儲存世代；重置後拒絕舊 Session，含其 CSRF token。
CREATE TABLE demo_generation (id INTEGER PRIMARY KEY CHECK (id=1), generation BIGINT NOT NULL);
INSERT INTO demo_generation VALUES (1,0);
